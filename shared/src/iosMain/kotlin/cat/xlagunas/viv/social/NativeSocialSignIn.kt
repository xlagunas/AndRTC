package cat.xlagunas.viv.social

import cat.xlagunas.core.scheduler.CoroutineDispatchers
import cat.xlagunas.user.social.SocialCredential
import cat.xlagunas.user.social.SocialSignIn
import cat.xlagunas.user.social.SocialSignInException
import cat.xlagunas.user.social.SocialSignInFailure
import cat.xlagunas.user.social.SocialSignOut
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.UIKit.UIViewController
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** [presenter] is the screen in front, over which Google opens its page. */
class NativeSocialSignIn(
    private val google: NativeGoogle,
    private val dispatchers: CoroutineDispatchers,
    private val presenter: () -> UIViewController,
) : SocialSignIn {
    override suspend fun signIn(nonce: String): SocialCredential =
        withContext(dispatchers.main) {
            suspendCancellableCoroutine { waiting ->
                fun fail(failure: SocialSignInFailure) {
                    if (waiting.isActive) waiting.resumeWithException(SocialSignInException(failure))
                }
                google.signIn(
                    nonce = nonce,
                    presenter = presenter(),
                    onToken = { token -> if (waiting.isActive) waiting.resume(SocialCredential(token)) },
                    onCancelled = { fail(SocialSignInFailure.Cancelled) },
                    onFailed = { fail(SocialSignInFailure.Unavailable) },
                )
            }
        }
}

/** Without [google] there is no account to forget. */
class NativeSocialSignOut(
    private val google: NativeGoogle?,
    private val dispatchers: CoroutineDispatchers,
) : SocialSignOut {
    override suspend fun signOut() {
        if (google != null) withContext(dispatchers.main) { google.signOut() }
    }
}
