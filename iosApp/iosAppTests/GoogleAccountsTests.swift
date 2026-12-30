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
        google.signIn(
            nonce: "nonce-1",
            presenter: screen,
            onToken: { answers.append("token \($0)") },
            onCancelled: { answers.append("cancelled") },
            onFailed: { answers.append("failed") }
        )
        return answers
    }
}

private final class FakeGoogleSession: GoogleSession {
    var answer: (String?, Error?) = (nil, nil)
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
        completion(answer.0, answer.1)
    }

    func signOut() { signOuts += 1 }
}
