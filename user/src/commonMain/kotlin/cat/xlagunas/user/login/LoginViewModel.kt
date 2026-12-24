package cat.xlagunas.user.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cat.xlagunas.core.message.AppMessage
import cat.xlagunas.core.navigation.Navigator
import cat.xlagunas.user.auth.AuthenticationCredentials
import cat.xlagunas.user.auth.AuthenticationRepository
import cat.xlagunas.user.auth.toAuthError
import cat.xlagunas.user.social.PendingSocialLogin
import cat.xlagunas.user.social.SocialCredential
import cat.xlagunas.user.social.SocialError
import cat.xlagunas.user.social.SocialException
import cat.xlagunas.user.social.SocialRepository
import cat.xlagunas.user.social.SocialSignInFailure
import co.touchlab.kermit.Logger
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val log = Logger.withTag("LoginViewModel")

@Inject
class LoginViewModel(
    private val authenticationRepository: AuthenticationRepository,
    private val loginCompletion: LoginCompletion,
    private val navigator: Navigator,
    private val socialRepository: SocialRepository,
    private val pendingSocialLogin: PendingSocialLogin,
) : ViewModel() {
    private val _loginState = MutableStateFlow<LoginState>(LoginState.Idle)
    val loginState: StateFlow<LoginState> = _loginState.asStateFlow()

    /** True when logging in will also link the Google account picked before. */
    val linking: StateFlow<Boolean> =
        pendingSocialLogin.value
            .map { it is PendingSocialLogin.Pending.Linking }
            .stateIn(viewModelScope, SharingStarted.Eagerly, pendingLinking() != null)

    // True from a successful login until linking ends: the token must not outlive the screen then, or a
    // later login, maybe of another user, would link it.
    private var linkInProgress = false

    fun login(
        username: String,
        password: String,
    ) {
        if (isBusy()) return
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
            val pending = pendingLinking()
            if (pending == null) {
                finish()
            } else {
                linkInProgress = true
                link(pending.idToken, askAgainIfExpired = true)
            }
        }
    }

    fun onCredential(credential: SocialCredential) {
        if (_loginState.value !is LoginState.RequestingCredential) return
        _loginState.value = LoginState.Loading
        viewModelScope.launch { link(credential.idToken, askAgainIfExpired = false) }
    }

    /** The user is logged in already, so any failure, cancelling included, only means Google is not linked. */
    fun onSignInFailure(failure: SocialSignInFailure) {
        if (_loginState.value !is LoginState.RequestingCredential) return
        log.i("Google not linked: $failure")
        _loginState.value = LoginState.Loading
        viewModelScope.launch { finish(AppMessage.GoogleNotLinked) }
    }

    fun cancelLinking() {
        if (pendingLinking() != null) pendingSocialLogin.clear()
    }

    private suspend fun link(
        idToken: String,
        askAgainIfExpired: Boolean,
    ) {
        try {
            socialRepository.link(idToken)
        } catch (e: SocialException) {
            if (e.error == SocialError.InvalidToken && askAgainIfExpired) {
                askGoogle()
            } else {
                finish(AppMessage.GoogleNotLinked)
            }
            return
        }
        finish(AppMessage.GoogleLinked)
    }

    private suspend fun askGoogle() {
        val nonce =
            try {
                socialRepository.requestNonce()
            } catch (e: SocialException) {
                finish(AppMessage.GoogleNotLinked)
                return
            }
        _loginState.value = LoginState.RequestingCredential(nonce)
    }

    /** [message] replaces the welcome message of the contacts home. */
    private suspend fun finish(message: AppMessage? = null) {
        if (linkInProgress) {
            linkInProgress = false
            pendingSocialLogin.clear()
        }
        loginCompletion.complete(message)
        _loginState.value = SuccessLoginState
    }

    override fun onCleared() {
        if (linkInProgress) pendingSocialLogin.clear()
    }

    private fun pendingLinking() = pendingSocialLogin.value.value as? PendingSocialLogin.Pending.Linking

    private fun isBusy() = _loginState.value.let { it is LoginState.Loading || it is LoginState.RequestingCredential }

    private fun handleErrorState(throwable: Throwable) {
        log.e("Error logging in user", throwable)
        _loginState.value = InvalidLoginState(throwable.toAuthError())
    }

    fun onLoginResultHandled() {
        _loginState.value = LoginState.Idle
    }

    fun navigateToRegistration() {
        // Creating an account is leaving linking mode: the token must not be linked to a later login.
        cancelLinking()
        navigator.navigateToRegistration()
    }
}
