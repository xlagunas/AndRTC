import UIKit
import XCTest

@testable import Viv

final class GoogleAccountsTests: XCTestCase {
    private let session = FakeGoogleSession()
    private lazy var google = GoogleAccounts(session: session)
    private let screen = UIViewController()

    func test_givenToken_whenSignIn_thenTokenOnly() {
        session.answer = ("id-token", nil)

        XCTAssertEqual(signIn(), ["token id-token"])
        XCTAssertEqual(session.nonces, ["nonce-1"])
        XCTAssertIdentical(session.presenter, screen)
    }

    func test_givenClosedPage_whenSignIn_thenCancelledOnly() {
        session.answer = (nil, NSError(domain: "com.google.GIDSignIn", code: -5))

        XCTAssertEqual(signIn(), ["cancelled"])
    }

    func test_givenAnyOtherError_whenSignIn_thenFailedOnly() {
        let keychain = NSError(domain: "com.google.GIDSignIn", code: -2)
        // The same number as a cancellation, from somebody else.
        let other = NSError(domain: "another", code: -5)
        for error in [keychain, other, URLError(.notConnectedToInternet) as NSError] {
            session.answer = (nil, error)

            XCTAssertEqual(signIn(), ["failed"], "\(error)")
        }
    }

    func test_givenNoTokenAndNoError_whenSignIn_thenFailedOnly() {
        session.answer = (nil, nil)

        XCTAssertEqual(signIn(), ["failed"])
    }

    func test_whenSignOut_thenTheSessionEnds() {
        google.signOut()

        XCTAssertEqual(session.signOuts, 1)
    }

    /// Google's page closes before its answer arrives, so another screen can ask meanwhile.
    func test_givenAnAnswerPending_whenAnotherSignsIn_thenEachGetsItsOwn() {
        session.holds = true
        var answers: [String] = []
        signIn { answers.append("first \($0)") }
        signIn { answers.append("second \($0)") }

        session.finish("token-a", nil)
        XCTAssertEqual(answers, ["first token token-a"])
        session.finish("token-b", nil)

        XCTAssertEqual(answers, ["first token token-a", "second token token-b"])
    }

    func test_givenOneWaiting_whenAThirdSignsIn_thenTheWaitingOneIsCancelled() {
        session.holds = true
        var answers: [String] = []
        signIn { answers.append("first \($0)") }
        signIn { answers.append("second \($0)") }
        signIn { answers.append("third \($0)") }

        session.finish(nil, NSError(domain: "com.google.GIDSignIn", code: -5))
        session.finish("token-c", nil)

        XCTAssertEqual(answers, ["second cancelled", "first cancelled", "third token token-c"])
    }

    /// The library keeps the account when it answers, also after a logout.
    func test_givenAnAnswerPending_whenSignedOut_thenSignsOutAgainAfterIt() {
        session.holds = true
        signIn { _ in }
        google.signOut()
        XCTAssertEqual(session.signOuts, 1)

        session.finish("token-a", nil)
        XCTAssertEqual(session.signOuts, 2)

        signIn { _ in }
        session.finish("token-b", nil)
        XCTAssertEqual(session.signOuts, 2)
    }

    func test_givenNoClient_whenMade_thenNoGoogle() {
        for id in [nil, "", ".apps.googleusercontent.com", "none.apps.googleusercontent.com"] {
            XCTAssertNil(GoogleSettings(clientId: id).make(), id ?? "nil")
        }
    }

    func test_givenClient_whenMade_thenGoogle() {
        XCTAssertNotNil(GoogleSettings(clientId: "123-abc.apps.googleusercontent.com").make())
    }

    /// Google comes back through this scheme: with another one, its page would stay open.
    func test_givenTheApp_thenItsUrlSchemeIsItsClientReversed() throws {
        let client = try XCTUnwrap(Bundle.main.object(forInfoDictionaryKey: "GIDClientID") as? String)
        let types = try XCTUnwrap(Bundle.main.object(forInfoDictionaryKey: "CFBundleURLTypes") as? [[String: Any]])
        let schemes = types.flatMap { $0["CFBundleURLSchemes"] as? [String] ?? [] }

        XCTAssertTrue(schemes.contains(client.split(separator: ".").reversed().joined(separator: ".")), "\(schemes)")
    }

    private func signIn() -> [String] {
        var answers: [String] = []
        signIn { answers.append($0) }
        return answers
    }

    private func signIn(onAnswer: @escaping (String) -> Void) {
        google.signIn(
            nonce: "nonce-1",
            presenter: screen,
            onToken: { onAnswer("token \($0)") },
            onCancelled: { onAnswer("cancelled") },
            onFailed: { onAnswer("failed") }
        )
    }
}

/// Like the library, it only remembers the last completion: a new request makes the one before go unanswered.
private final class FakeGoogleSession: GoogleSession {
    var answer: (String?, Error?) = (nil, nil)
    /// Whether answers wait for `finish`.
    var holds = false
    private var completion: ((String?, Error?) -> Void)?
    private(set) var nonces: [String] = []
    private(set) var presenter: UIViewController?
    private(set) var signOuts = 0

    func signIn(
        presenting: UIViewController,
        nonce: String,
        completion: @escaping (_ idToken: String?, _ error: Error?) -> Void
    ) {
        nonces.append(nonce)
        presenter = presenting
        self.completion = completion
        if !holds { finish(answer.0, answer.1) }
    }

    func finish(_ idToken: String?, _ error: Error?) {
        let completion = completion
        self.completion = nil
        completion?(idToken, error)
    }

    func signOut() { signOuts += 1 }
}
