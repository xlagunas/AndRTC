package cat.xlagunas.user.social

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cat.xlagunas.core.navigation.Navigator
import cat.xlagunas.user.login.LoginCompletion
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SocialRegisterForm(
    val username: String,
    val firstName: String,
    val lastName: String,
)

class SocialRegisterUiState(
    /** Null: nothing is pending, so there is no form to show. */
    val suggestion: SocialSuggestion?,
    /** A free username to offer after the chosen one was taken. */
    val proposedUsername: String?,
    val step: SocialLoginState,
    /** Another Google account was picked: the details changed and nothing was registered. */
    val accountChanged: Boolean,
)

/** "Choose your username", for a Google user that has no account yet. */
@Inject
class SocialRegisterViewModel(
    private val socialRepository: SocialRepository,
    private val pendingSocialLogin: PendingSocialLogin,
    private val loginCompletion: LoginCompletion,
    private val navigator: Navigator,
) : ViewModel() {
    private var registration = pendingSocialLogin.value.value as? PendingSocialLogin.Pending.Registration

    // What to send once Google answers again, after it refused an expired token.
    private var typed: SocialRegisterForm? = null

    private val _state =
        MutableStateFlow(SocialRegisterUiState(registration?.suggestion, null, SocialLoginState.Idle, false))
    val state: StateFlow<SocialRegisterUiState> = _state.asStateFlow()

    /**
     * The host calls this each time the screen is in front. Without a pending registration, because the
     * app was killed and the token is gone, it goes back to Log in. It cannot be done on creation: after a
     * process death the screen is created before navigation is possible.
     */
    fun onScreenShown() {
        if (_state.value.suggestion == null) navigator.navigateToLogin()
    }

    fun register(form: SocialRegisterForm) {
        val pending = registration ?: return
        if (isBusy()) return
        typed = form
        setStep(SocialLoginState.Working)
        viewModelScope.launch { send(pending.idToken, form, askAgainIfExpired = true) }
    }

    fun haveAccount() {
        val pending = registration ?: return
        if (_state.value.step is SocialLoginState.Working) return
        link(pending.idToken)
    }

    fun onCredential(credential: SocialCredential) {
        val pending = registration ?: return
        val form = typed ?: return
        if (_state.value.step !is SocialLoginState.RequestingCredential) return
        setStep(SocialLoginState.Working)
        viewModelScope.launch {
            try {
                when (val result = socialRepository.login(credential.idToken)) {
                    SocialLoginResult.Authenticated -> complete()
                    is SocialLoginResult.RegistrationRequired -> {
                        val sameAccount = result.suggestion.email == pending.suggestion.email
                        start(credential.idToken, if (sameAccount) pending.suggestion else result.suggestion)
                        if (sameAccount) {
                            send(credential.idToken, form, askAgainIfExpired = false)
                        } else {
                            _state.value =
                                SocialRegisterUiState(result.suggestion, null, SocialLoginState.Idle, accountChanged = true)
                        }
                    }
                }
            } catch (e: SocialException) {
                if (e.error == SocialError.EmailInUse) link(credential.idToken) else setStep(failed(e.error))
            }
        }
    }

    fun onSignInFailure(failure: SocialSignInFailure) {
        if (_state.value.step !is SocialLoginState.RequestingCredential) return
        setStep(
            if (failure == SocialSignInFailure.Cancelled) {
                SocialLoginState.Idle
            } else {
                SocialLoginState.Failed(SocialLoginFailure.SignIn(failure))
            },
        )
    }

    fun onFailureShown() {
        if (_state.value.step is SocialLoginState.Failed) setStep(SocialLoginState.Idle)
    }

    override fun onCleared() {
        // Leaving the screen drops the token, unless it is now waiting to be linked.
        val current = pendingSocialLogin.value.value
        if (current is PendingSocialLogin.Pending.Registration && current.idToken == registration?.idToken) {
            pendingSocialLogin.clear()
        }
    }

    private suspend fun send(
        idToken: String,
        form: SocialRegisterForm,
        askAgainIfExpired: Boolean,
    ) {
        try {
            socialRepository.register(idToken, form.username, form.firstName, form.lastName)
        } catch (e: SocialException) {
            when {
                e.error == SocialError.EmailInUse -> link(idToken)
                e.error == SocialError.InvalidToken && askAgainIfExpired -> askGoogle()
                e.error == SocialError.UsernameTaken && !e.suggestion?.username.isNullOrEmpty() ->
                    _state.value =
                        SocialRegisterUiState(
                            _state.value.suggestion,
                            e.suggestion?.username,
                            SocialLoginState.Idle,
                            _state.value.accountChanged,
                        )

                else -> setStep(failed(e.error))
            }
            return
        }
        complete()
    }

    private suspend fun askGoogle() {
        setStep(
            try {
                SocialLoginState.RequestingCredential(socialRepository.requestNonce())
            } catch (e: SocialException) {
                failed(e.error)
            },
        )
    }

    private suspend fun complete() {
        registration = null
        pendingSocialLogin.clear()
        loginCompletion.complete()
        setStep(SocialLoginState.Idle)
    }

    private fun start(
        idToken: String,
        suggestion: SocialSuggestion,
    ) {
        pendingSocialLogin.startRegistration(idToken, suggestion)
        registration = pendingSocialLogin.value.value as PendingSocialLogin.Pending.Registration
    }

    private fun link(idToken: String) {
        pendingSocialLogin.startLinking(idToken)
        setStep(SocialLoginState.Idle)
        navigator.navigateToLogin()
    }

    private fun isBusy() = _state.value.step.let { it is SocialLoginState.Working || it is SocialLoginState.RequestingCredential }

    private fun setStep(step: SocialLoginState) {
        _state.update { SocialRegisterUiState(it.suggestion, it.proposedUsername, step, it.accountChanged) }
    }

    private fun failed(error: SocialError) = SocialLoginState.Failed(SocialLoginFailure.Server(error))
}
