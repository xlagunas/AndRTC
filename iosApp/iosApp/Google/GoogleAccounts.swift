import GoogleSignIn
import os
import Shared
import UIKit

private let log = Logger(subsystem: "dev.xlagunas.viv", category: "GoogleAccounts")

/// What `GoogleAccounts` needs from Google's library, so its tests need neither the network nor an account.
protocol GoogleSession {
    func signIn(
        presenting: UIViewController,
        nonce: String,
        completion: @escaping (_ idToken: String?, _ error: Error?) -> Void
    )
    func signOut()
}

/// Google sign-in for the shared code. It never logs a token, a nonce or a message of Google.
///
/// It asks the library for one thing at a time. Google's page closes before its answer arrives, so another screen can
/// ask meanwhile, and the library would give it the answer of the first one. Use it from the main thread.
final class GoogleAccounts: NativeGoogle {
    private let session: GoogleSession
    private var isAsking = false
    private var waiting: (start: () -> Void, cancel: () -> Void)?
    private var signsOutAfterAnswer = false

    init(session: GoogleSession) {
        self.session = session
    }

    func signIn(
        nonce: String,
        presenter: UIViewController,
        onToken: @escaping (String) -> Void,
        onCancelled: @escaping () -> Void,
        onFailed: @escaping () -> Void
    ) {
        if isAsking {
            waiting?.cancel()
            waiting = (
                start: { [unowned self] in
                    signIn(
                        nonce: nonce,
                        presenter: presenter,
                        onToken: onToken,
                        onCancelled: onCancelled,
                        onFailed: onFailed
                    )
                },
                cancel: onCancelled
            )
            return
        }
        isAsking = true
        session.signIn(presenting: presenter, nonce: nonce) { [self] idToken, error in
            finishAsking()
            defer { startWaiting() }
            if let idToken {
                onToken(idToken)
            } else if (error as? GIDSignInError)?.code == .canceled {
                onCancelled()
            } else {
                let reason = (error as NSError?).map { "\($0.domain) \($0.code)" } ?? "no token"
                log.warning("Google sign-in failed: \(reason, privacy: .public)")
                onFailed()
            }
        }
    }

    func signOut() {
        session.signOut()
        // The library keeps the account when it answers.
        signsOutAfterAnswer = isAsking
    }

    private func finishAsking() {
        isAsking = false
        if signsOutAfterAnswer { session.signOut() }
        signsOutAfterAnswer = false
    }

    private func startWaiting() {
        let next = waiting
        waiting = nil
        next?.start()
    }
}

/// `GIDSignIn` reads the clients (`GIDClientID` and `GIDServerClientID`) from Info.plist. The token it returns is for
/// the server client, the same one as on Android.
struct GoogleSignInSession: GoogleSession {
    func signIn(
        presenting: UIViewController,
        nonce: String,
        completion: @escaping (_ idToken: String?, _ error: Error?) -> Void
    ) {
        GIDSignIn.sharedInstance.signIn(
            withPresenting: presenting,
            hint: nil,
            additionalScopes: nil,
            nonce: nonce
        ) { result, error in
            completion(result?.user.idToken?.tokenString, error)
        }
    }

    func signOut() {
        GIDSignIn.sharedInstance.signOut()
    }
}

/// The Google client of this build. Without one (`VIV_GOOGLE_CLIENT = none`) the app offers no Google.
struct GoogleSettings {
    private static let suffix = ".apps.googleusercontent.com"
    let clientId: String?

    func make() -> NativeGoogle? {
        guard let clientId, clientId.hasSuffix(Self.suffix) else { return nil }
        let name = clientId.dropLast(Self.suffix.count)
        guard !name.isEmpty, name != "none" else { return nil }
        return GoogleAccounts(session: GoogleSignInSession())
    }
}
