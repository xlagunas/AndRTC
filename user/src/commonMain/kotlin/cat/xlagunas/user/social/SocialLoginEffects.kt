package cat.xlagunas.user.social

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import cat.xlagunas.designsystem.components.VivMessages
import org.jetbrains.compose.resources.getString

/** What "Continue with Google" needs besides its button: asking [signIn], and showing what went wrong. */
@Composable
internal fun SocialLoginEffects(
    viewModel: SocialLoginViewModel,
    state: SocialLoginState,
    signIn: SocialSignIn,
    messages: VivMessages,
) {
    SocialSignInEffect(
        nonce = (state as? SocialLoginState.RequestingCredential)?.nonce,
        signIn = signIn,
        onCredential = viewModel::onCredential,
        onFailure = viewModel::onSignInFailure,
    )
    LaunchedEffect(state) {
        when (state) {
            is SocialLoginState.Failed -> {
                messages.show { getString(state.reason.message()) }
                viewModel.onFailureShown()
            }
            // The last error says nothing about this attempt. Both: a fast answer skips the first.
            is SocialLoginState.Working, is SocialLoginState.RequestingCredential -> messages.dismiss()
            is SocialLoginState.Idle -> Unit
        }
    }
}
