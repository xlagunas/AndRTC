package cat.xlagunas.user.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cat.xlagunas.core.navigation.Navigator
import cat.xlagunas.user.auth.AuthenticationCredentials
import cat.xlagunas.user.auth.AuthenticationRepository
import cat.xlagunas.user.auth.toAuthError
import co.touchlab.kermit.Logger
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private val log = Logger.withTag("LoginViewModel")

@Inject
class LoginViewModel(
    private val authenticationRepository: AuthenticationRepository,
    private val loginCompletion: LoginCompletion,
    private val navigator: Navigator,
) : ViewModel() {
    private val _loginState = MutableStateFlow<LoginState>(LoginState.Idle)
    val loginState: StateFlow<LoginState> = _loginState.asStateFlow()

    fun login(
        username: String,
        password: String,
    ) {
        if (_loginState.value is LoginState.Loading) return
        _loginState.value = LoginState.Loading
        viewModelScope.launch {
            try {
                authenticationRepository.login(AuthenticationCredentials(username, password))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                handleErrorState(e)
                return@launch
            }
            loginCompletion.complete()
            _loginState.value = SuccessLoginState
        }
    }

    private fun handleErrorState(throwable: Throwable) {
        log.e("Error logging in user", throwable)
        _loginState.value = InvalidLoginState(throwable.toAuthError())
    }

    fun onLoginResultHandled() {
        _loginState.value = LoginState.Idle
    }

    fun navigateToRegistration() {
        navigator.navigateToRegistration()
    }
}
