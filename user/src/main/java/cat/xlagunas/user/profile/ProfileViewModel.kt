package cat.xlagunas.user.profile

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import cat.xlagunas.core.navigation.Navigator
import cat.xlagunas.push.PushTokenRepository
import cat.xlagunas.user.User
import cat.xlagunas.user.auth.AuthenticationRepository
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import javax.inject.Inject

private val log = Logger.withTag("ProfileViewModel")

class ProfileViewModel
    @Inject
    constructor(
        private val authenticationRepository: AuthenticationRepository,
        private val pushTokenRepository: PushTokenRepository,
        private val navigator: Navigator,
    ) : ViewModel() {
        val user: LiveData<User> =
            authenticationRepository.getUser()
                .catch { log.e("Error observing user", it) }
                .asLiveData()

        private val _logoutState = MutableLiveData<LogoutState>(LogoutState.Idle)
        val logoutState: LiveData<LogoutState> = _logoutState

        fun logout() {
            if (_logoutState.value == LogoutState.InProgress) return
            _logoutState.value = LogoutState.InProgress
            viewModelScope.launch {
                try {
                    pushTokenRepository.invalidatePushToken()
                    authenticationRepository.logoutUser()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    log.e("Error logging out user", e)
                    _logoutState.postValue(LogoutState.Error)
                    return@launch
                }
                navigator.navigateToLogin()
            }
        }

        fun onLogoutErrorShown() {
            if (_logoutState.value == LogoutState.Error) _logoutState.value = LogoutState.Idle
        }
    }
