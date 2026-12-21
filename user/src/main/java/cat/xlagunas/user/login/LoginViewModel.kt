package cat.xlagunas.user.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cat.xlagunas.core.message.AppMessage
import cat.xlagunas.core.message.AppMessages
import cat.xlagunas.core.navigation.Navigator
import cat.xlagunas.push.PushTokenRepository
import cat.xlagunas.user.auth.AuthenticationCredentials
import cat.xlagunas.user.auth.AuthenticationRepository
import cat.xlagunas.user.auth.toAuthError
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

private val log = Logger.withTag("LoginViewModel")

class LoginViewModel
    @Inject
    constructor(
        private val authenticationRepository: AuthenticationRepository,
        private val pushTokenRepository: PushTokenRepository,
        private val navigator: Navigator,
        private val appMessages: AppMessages,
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
                // The user is already logged in at this point: a push token registration failure
                // must not be reported as a login error.
                try {
                    pushTokenRepository.registerPushToken()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    log.w("Error registering push token", e)
                }
                onSuccessfullyLogged(username)
            }
        }

        private fun onSuccessfullyLogged(username: String) {
            _loginState.value = SuccessLoginState
            // Shown by the contacts home: a snackbar here would outlive this screen and cover its FAB.
            appMessages.post(AppMessage.WelcomeBack(username))
            navigator.navigateToContacts()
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
