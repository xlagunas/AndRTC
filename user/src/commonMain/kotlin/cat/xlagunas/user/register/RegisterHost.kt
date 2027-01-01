package cat.xlagunas.user.register

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cat.xlagunas.designsystem.components.VivMessages
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.registration_successful
import cat.xlagunas.user.auth.message
import cat.xlagunas.user.social.SocialLoginEffects
import cat.xlagunas.user.social.SocialLoginViewModel
import cat.xlagunas.user.social.SocialSignIn
import cat.xlagunas.user.social.isReady
import org.jetbrains.compose.resources.getString

/** Connects [RegisterScreen] to its ViewModels. Without [signIn] it offers no Google. */
@Composable
fun RegisterHost(
    viewModel: RegisterViewModel,
    socialViewModel: SocialLoginViewModel,
    messages: VivMessages,
    signIn: SocialSignIn?,
    onBack: () -> Unit,
) {
    val state by viewModel.registrationState.collectAsStateWithLifecycle()
    val social by socialViewModel.state.collectAsStateWithLifecycle()
    var username by rememberSaveable { mutableStateOf("") }
    if (signIn != null) SocialLoginEffects(socialViewModel, social, signIn, messages)
    LaunchedEffect(state) {
        when (val current = state) {
            is RegistrationError -> messages.show { getString(current.error.message()) }
            is Success -> {
                val registered = username
                messages.show { getString(Res.string.registration_successful, registered) }
            }
            is RegistrationState.Idle, is RegistrationState.Loading -> return@LaunchedEffect
        }
        viewModel.onRegistrationResultHandled()
    }
    RegisterScreen(
        state = state,
        onRegister = { form ->
            username = form.username
            viewModel.register(RegisterUserConverter().toUser(form))
        },
        onBack = onBack,
        onGoogle = if (signIn != null) socialViewModel::start else null,
        googleEnabled = social.isReady() && state != RegistrationState.Loading,
        googleBusy = !social.isReady(),
    )
}
