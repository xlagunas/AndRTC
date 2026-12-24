package cat.xlagunas.user.social

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException

private val log = Logger.withTag("SocialSignInEffect")

/**
 * Asks [signIn] for a credential once for every [nonce] (null: nothing to ask). If the effect leaves
 * the composition first, the request is cancelled and nothing is reported; a new composition with the
 * same state, such as after a rotation, asks again.
 */
@Composable
fun SocialSignInEffect(
    nonce: String?,
    signIn: SocialSignIn,
    onCredential: (SocialCredential) -> Unit,
    onFailure: (SocialSignInFailure) -> Unit,
) {
    val currentSignIn by rememberUpdatedState(signIn)
    val currentOnCredential by rememberUpdatedState(onCredential)
    val currentOnFailure by rememberUpdatedState(onFailure)
    LaunchedEffect(nonce) {
        if (nonce == null) return@LaunchedEffect
        val credential =
            try {
                currentSignIn.signIn(nonce)
            } catch (e: CancellationException) {
                throw e
            } catch (e: SocialSignInException) {
                currentOnFailure(e.failure)
                return@LaunchedEffect
            } catch (e: Throwable) {
                // Only the type: a provider's message could quote the token or the nonce.
                log.w("Google sign-in failed (${e::class.simpleName})")
                currentOnFailure(SocialSignInFailure.Unavailable)
                return@LaunchedEffect
            }
        currentOnCredential(credential)
    }
}
