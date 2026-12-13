package cat.xlagunas.user.register

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cat.xlagunas.core.navigation.Navigator
import cat.xlagunas.user.User
import cat.xlagunas.user.auth.AuthenticationRepository
import cat.xlagunas.user.auth.toAuthError
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

private val log = Logger.withTag("RegisterViewModel")

class RegisterViewModel
    @Inject
    constructor(
        private val userRepository: AuthenticationRepository,
        private val navigator: Navigator,
    ) : ViewModel() {
        private val _registrationState = MutableStateFlow<RegistrationState>(RegistrationState.Idle)
        val registrationState: StateFlow<RegistrationState> = _registrationState.asStateFlow()

        fun register(user: User) {
            if (_registrationState.value is RegistrationState.Loading) return
            _registrationState.value = RegistrationState.Loading
            viewModelScope.launch {
                try {
                    userRepository.registerUser(user)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    log.e("Error registering user", e)
                    _registrationState.value = RegistrationError(e.toAuthError())
                    return@launch
                }
                _registrationState.value = Success
                navigator.navigateToLogin()
            }
        }

        fun onRegistrationResultHandled() {
            _registrationState.value = RegistrationState.Idle
        }
    }
