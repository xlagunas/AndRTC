package cat.xlagunas.user.login

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cat.xlagunas.designsystem.components.VivMessages
import cat.xlagunas.user.auth.message
import org.jetbrains.compose.resources.getString

/** Connects [LoginScreen] to its ViewModel. It offers no Google sign-in yet. */
@Composable
fun LoginHost(
    viewModel: LoginViewModel,
    messages: VivMessages,
) {
    val state by viewModel.loginState.collectAsStateWithLifecycle()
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
    )
}
