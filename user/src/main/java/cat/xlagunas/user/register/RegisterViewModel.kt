package cat.xlagunas.user.register

import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cat.xlagunas.core.navigation.Navigator
import cat.xlagunas.user.User
import cat.xlagunas.user.auth.AuthenticationRepository
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import javax.inject.Inject

private val log = Logger.withTag("RegisterViewModel")

class RegisterViewModel
    @Inject
    constructor(
        private val userRepository: AuthenticationRepository,
        private val navigator: Navigator,
    ) : ViewModel() {
        val onRegistration: MutableLiveData<RegistrationState> = MutableLiveData()

        fun register(user: User) {
            viewModelScope.launch {
                try {
                    userRepository.registerUser(user)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    log.e("Error registering user", e)
                    onRegistration.value = RegistrationError(e.message)
                    return@launch
                }
                onRegistration.value = Success
                navigator.navigateToLogin()
            }
        }
    }
