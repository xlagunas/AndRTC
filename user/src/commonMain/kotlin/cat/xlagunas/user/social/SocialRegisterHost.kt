package cat.xlagunas.user.social

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import cat.xlagunas.designsystem.components.VivMessages
import org.jetbrains.compose.resources.getString

/** Connects [SocialRegisterScreen] to its ViewModel. Only Google leads here, so [signIn] is only null in builds without it. */
@Composable
fun SocialRegisterHost(
    viewModel: SocialRegisterViewModel,
    messages: VivMessages,
    signIn: SocialSignIn?,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.onScreenShown() }
    }
    if (signIn != null) {
        // Again, if the token expired while the person was typing.
        SocialSignInEffect(
            nonce = (state.step as? SocialLoginState.RequestingCredential)?.nonce,
            signIn = signIn,
            onCredential = viewModel::onCredential,
            onFailure = viewModel::onSignInFailure,
        )
    }
    LaunchedEffect(state.step) {
        when (val step = state.step) {
            is SocialLoginState.Failed -> {
                messages.show { getString(step.reason.message()) }
                viewModel.onFailureShown()
            }
            // The last error says nothing about this attempt. Both: a fast answer skips the first.
            is SocialLoginState.Working, is SocialLoginState.RequestingCredential -> messages.dismiss()
            is SocialLoginState.Idle -> Unit
        }
    }
    SocialRegisterScreen(
        state = state,
        onRegister = viewModel::register,
        onHaveAccount = viewModel::haveAccount,
        onBack = onBack,
    )
}
