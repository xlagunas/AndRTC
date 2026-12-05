package cat.xlagunas.user.login

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cat.xlagunas.core.navigation.Navigator
import cat.xlagunas.push.PushTokenRepository
import cat.xlagunas.user.auth.AuthenticationCredentials
import cat.xlagunas.user.auth.AuthenticationRepository
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

private val log = Logger.withTag("LoginViewModel")

class LoginViewModel
    @Inject
    constructor(
        private val authenticationRepository: AuthenticationRepository,
        private val pushTokenRepository: PushTokenRepository,
        private val navigator: Navigator,
    ) : ViewModel() {
        private val liveData: LiveData<LoginState> = MutableLiveData()

        fun login(
            username: String,
            password: String,
        ) {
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
                onSuccessfullyLogged()
            }
        }

        private fun onSuccessfullyLogged() {
            (liveData as MutableLiveData).postValue(SuccessLoginState)
            navigator.navigateToProfile()
        }

        private fun handleErrorState(throwable: Throwable) {
            log.e("Error logging in user", throwable)
            val stateError =
                if (throwable is HttpException) {
                    when (throwable.code()) {
                        409 -> InvalidLoginState("User already registered")
                        401 -> InvalidLoginState("Authentication error")
                        else -> InvalidLoginState(throwable.message())
                    }
                } else {
                    InvalidLoginState(throwable.message ?: "Something went wrong")
                }

            (liveData as MutableLiveData).postValue(stateError)
        }

        fun onLoginStateChange(): LiveData<LoginState> {
            return liveData
        }

        fun navigateToRegistration() {
            navigator.navigateToRegistration()
        }
    }
