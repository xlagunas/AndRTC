#if E2E
    import Shared
    import UIKit

    /// A Google that needs no account: the fake backend takes any token. Only in the E2E configuration.
    final class E2eGoogle: NativeGoogle {
        func signIn(
            nonce _: String,
            presenter _: UIViewController,
            onToken: @escaping (String) -> Void,
            onCancelled _: @escaping () -> Void,
            onFailed _: @escaping () -> Void
        ) {
            onToken("e2e-id-token")
        }

        func signOut() {}
    }
#endif
