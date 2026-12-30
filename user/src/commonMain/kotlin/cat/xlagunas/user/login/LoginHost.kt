package cat.xlagunas.user.login

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cat.xlagunas.designsystem.components.VivMessages
import cat.xlagunas.user.auth.message
import cat.xlagunas.user.social.SocialLoginEffects
import cat.xlagunas.user.social.SocialLoginViewModel
import cat.xlagunas.user.social.SocialSignIn
import cat.xlagunas.user.social.SocialSignInEffect
import cat.xlagunas.user.social.isReady
import org.jetbrains.compose.resources.getString

/** Connects [LoginScreen] to its ViewModels. Without [signIn] it offers no Google. */
@Composable
fun LoginHost(
    viewModel: LoginViewModel,
    socialViewModel: SocialLoginViewModel,
    messages: VivMessages,
    signIn: SocialSignIn?,
) {
    val state by viewModel.loginState.collectAsStateWithLifecycle()
    val linking by viewModel.linking.collectAsStateWithLifecycle()
    val social by socialViewModel.state.collectAsStateWithLifecycle()
    if (signIn != null) {
        SocialLoginEffects(socialViewModel, social, signIn, messages)
        // Again, if the token to link expired.
        SocialSignInEffect(
            nonce = (state as? LoginState.RequestingCredential)?.nonce,
            signIn = signIn,
            onCredential = viewModel::onCredential,
            onFailure = viewModel::onSignInFailure,
        )
    }
    LaunchedEffect(state) {
        when (val current = state) {
            // The contacts home shows the welcome message (see AppMessages).
            is SuccessLoginState -> Unit
            is InvalidLoginState -> messages.show { getString(current.error.message()) }
            // The last error says nothing about this attempt, and must not follow the person into contacts.
            is LoginState.Loading -> {
                messages.dismiss()
                return@LaunchedEffect
            }
            is LoginState.Idle, is LoginState.RequestingCredential -> return@LaunchedEffect
        }
        viewModel.onLoginResultHandled()
    }
    LoginScreen(
        state = state,
        onLogin = viewModel::login,
        onCreateAccount = viewModel::navigateToRegistration,
        linking = linking,
        onCancelLinking = viewModel::cancelLinking,
        onGoogle = if (signIn != null) socialViewModel::start else null,
        googleEnabled = social.isReady() && state != LoginState.Loading,
        googleBusy = !social.isReady(),
    )
}
