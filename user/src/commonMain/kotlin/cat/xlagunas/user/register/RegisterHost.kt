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
import org.jetbrains.compose.resources.getString

/** Connects [RegisterScreen] to its ViewModel. It offers no Google sign-in yet. */
@Composable
fun RegisterHost(
    viewModel: RegisterViewModel,
    messages: VivMessages,
    onBack: () -> Unit,
) {
    val state by viewModel.registrationState.collectAsStateWithLifecycle()
    var username by rememberSaveable { mutableStateOf("") }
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
    )
}
