package cat.xlagunas.viv.social

import platform.UIKit.UIViewController

/**
 * Google sign-in, implemented in Swift because its library is a Swift package. It is called on the main thread, and
 * answers there. It must not keep the callbacks after answering: they hold the screen that asked.
 */
interface NativeGoogle {
    /** Shows Google's page over [presenter] and calls one of the callbacks, once. The token carries [nonce]. */
    fun signIn(
        nonce: String,
        presenter: UIViewController,
        onToken: (String) -> Unit,
        /** The person closed the page, or it could not open: the library does not tell them apart. */
        onCancelled: () -> Unit,
        onFailed: () -> Unit,
    )

    /** Forgets the account, so the next person can choose another one. */
    fun signOut()
}
