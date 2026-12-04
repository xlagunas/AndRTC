package cat.xlagunas.user.register

import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cat.xlagunas.core.OpenForTesting
import cat.xlagunas.core.navigation.Navigator
import cat.xlagunas.user.User
import cat.xlagunas.user.auth.AuthenticationRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@OpenForTesting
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
                    Timber.e(e, "Error registering user")
                    onRegistration.value = RegistrationError(e.message)
                    return@launch
                }
                onRegistration.value = Success
                navigator.navigateToLogin()
            }
        }
    }
