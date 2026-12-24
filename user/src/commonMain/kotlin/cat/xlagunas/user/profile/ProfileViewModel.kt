package cat.xlagunas.user.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cat.xlagunas.core.navigation.Navigator
import cat.xlagunas.core.notification.NotificationAccess
import cat.xlagunas.push.PushTokenRepository
import cat.xlagunas.user.auth.AuthenticationRepository
import co.touchlab.kermit.Logger
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val log = Logger.withTag("ProfileViewModel")

@Inject
class ProfileViewModel(
    private val authenticationRepository: AuthenticationRepository,
    private val pushTokenRepository: PushTokenRepository,
    private val navigator: Navigator,
    private val notificationAccess: NotificationAccess,
) : ViewModel() {
    val user: StateFlow<ProfileUserState> =
        authenticationRepository.getUser()
            .map<_, ProfileUserState> { ProfileUserState.Loaded(it) }
            .catch { log.e("Error observing user", it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileUserState.Loading)

    private val _logoutState = MutableStateFlow<LogoutState>(LogoutState.Idle)
    val logoutState: StateFlow<LogoutState> = _logoutState.asStateFlow()

    private val _notificationsOff = MutableStateFlow(!notificationAccess.areEnabled())

    /** True while the system does not let incoming calls be shown. */
    val notificationsOff: StateFlow<Boolean> = _notificationsOff.asStateFlow()

    /** The system does not report changes: the screen calls it whenever it comes back. */
    fun refreshNotifications() {
        _notificationsOff.value = !notificationAccess.areEnabled()
    }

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
                _logoutState.value = LogoutState.Error
                return@launch
            }
            navigator.navigateToLogin()
        }
    }

    fun onLogoutErrorShown() {
        if (_logoutState.value == LogoutState.Error) _logoutState.value = LogoutState.Idle
    }
}
