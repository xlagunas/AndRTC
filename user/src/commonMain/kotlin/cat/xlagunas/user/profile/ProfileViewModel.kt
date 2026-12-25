package cat.xlagunas.user.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cat.xlagunas.core.di.ApplicationScope
import cat.xlagunas.core.navigation.Navigator
import cat.xlagunas.core.notification.NotificationAccess
import cat.xlagunas.push.PushTokenRepository
import cat.xlagunas.user.auth.AuthenticationRepository
import cat.xlagunas.user.social.SocialCredential
import cat.xlagunas.user.social.SocialError
import cat.xlagunas.user.social.SocialException
import cat.xlagunas.user.social.SocialLoginFailure
import cat.xlagunas.user.social.SocialRepository
import cat.xlagunas.user.social.SocialSignInFailure
import cat.xlagunas.user.social.SocialSignOut
import co.touchlab.kermit.Logger
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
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
    private val socialRepository: SocialRepository,
    private val socialSignOut: SocialSignOut,
    @ApplicationScope private val applicationScope: CoroutineScope,
) : ViewModel() {
    val user: StateFlow<ProfileUserState> =
        authenticationRepository.getUser()
            .map<_, ProfileUserState> { ProfileUserState.Loaded(it) }
            .catch { log.e("Error observing user", it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileUserState.Loading)

    private val _logoutState = MutableStateFlow<LogoutState>(LogoutState.Idle)
    val logoutState: StateFlow<LogoutState> = _logoutState.asStateFlow()

    private val _linkState = MutableStateFlow<LinkState>(LinkState.Idle)
    val linkState: StateFlow<LinkState> = _linkState.asStateFlow()

    private var linkJob: Job? = null

    // An expired Google token asks Google again, but only once for every tap.
    private var askedAgain = false

    private val _notificationsOff = MutableStateFlow(!notificationAccess.areEnabled())

    /** True while the system does not let incoming calls be shown. */
    val notificationsOff: StateFlow<Boolean> = _notificationsOff.asStateFlow()

    /** The system does not report changes: the screen calls it whenever it comes back. */
    fun refreshNotifications() {
        _notificationsOff.value = !notificationAccess.areEnabled()
    }

    /** Whether the system can still ask. If not, only its settings can turn notifications on. */
    fun canAskForNotifications(): Boolean = notificationAccess.needsPermission()

    fun linkGoogle() {
        if (!_linkState.value.isReady() || _logoutState.value == LogoutState.InProgress) return
        askedAgain = false
        _linkState.value = LinkState.Working
        linkJob = viewModelScope.launch { requestCredential() }
    }

    fun onCredential(credential: SocialCredential) {
        if (_linkState.value !is LinkState.RequestingCredential) return
        _linkState.value = LinkState.Working
        linkJob = viewModelScope.launch { link(credential.idToken) }
    }

    fun onSignInFailure(failure: SocialSignInFailure) {
        if (_linkState.value !is LinkState.RequestingCredential) return
        _linkState.value =
            if (failure == SocialSignInFailure.Cancelled) {
                LinkState.Idle
            } else {
                LinkState.Failed(SocialLoginFailure.SignIn(failure))
            }
    }

    fun onLinkResultShown() {
        val current = _linkState.value
        if (current is LinkState.Linked || current is LinkState.Failed) _linkState.value = LinkState.Idle
    }

    private suspend fun requestCredential() {
        _linkState.value =
            try {
                LinkState.RequestingCredential(socialRepository.requestNonce())
            } catch (e: SocialException) {
                failed(e.error)
            }
    }

    private suspend fun link(idToken: String) {
        try {
            socialRepository.link(idToken)
        } catch (e: SocialException) {
            if (e.error == SocialError.InvalidToken && !askedAgain) {
                askedAgain = true
                requestCredential()
            } else {
                _linkState.value = failed(e.error)
            }
            return
        }
        _linkState.value = LinkState.Linked
    }

    private fun failed(error: SocialError) = LinkState.Failed(SocialLoginFailure.Server(error))

    fun logout() {
        if (_logoutState.value == LogoutState.InProgress) return
        _logoutState.value = LogoutState.InProgress
        // Nothing of a link in progress may happen, or be shown, after the logout.
        val linking = linkJob
        linking?.cancel()
        _linkState.value = LinkState.Idle
        viewModelScope.launch {
            // Wait for it: a link that is refreshing the user must not store it again afterwards.
            linking?.join()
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
            // Not in viewModelScope: this screen is gone as soon as Log in opens.
            applicationScope.launch { signOutOfGoogle() }
            navigator.navigateToLogin()
        }
    }

    private suspend fun signOutOfGoogle() {
        try {
            socialSignOut.signOut()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            // The user is logged out already: nothing to tell them.
            log.w("Error signing out of Google (${e::class.simpleName})")
        }
    }

    fun onLogoutErrorShown() {
        if (_logoutState.value == LogoutState.Error) _logoutState.value = LogoutState.Idle
    }
}
