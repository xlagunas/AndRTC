package cat.xlagunas.user.social

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cat.xlagunas.core.navigation.Navigator
import cat.xlagunas.user.login.LoginCompletion
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface SocialLoginState {
    data object Idle : SocialLoginState

    data object Working : SocialLoginState

    /** The screen has to ask Google with [nonce]. Not a data class: the nonce must not be printed. */
    class RequestingCredential(val nonce: String) : SocialLoginState

    data class Failed(val reason: SocialLoginFailure) : SocialLoginState
}

/** Whether the Google button can be tapped. */
fun SocialLoginState.isReady() = this is SocialLoginState.Idle || this is SocialLoginState.Failed

sealed interface SocialLoginFailure {
    data class Server(val error: SocialError) : SocialLoginFailure

    /** Never [SocialSignInFailure.Cancelled]: cancelling is not an error. */
    data class SignIn(val failure: SocialSignInFailure) : SocialLoginFailure
}

/** "Continue with Google", the same on the log in and register screens. */
@Inject
class SocialLoginViewModel(
    private val socialRepository: SocialRepository,
    private val pendingSocialLogin: PendingSocialLogin,
    private val loginCompletion: LoginCompletion,
    private val navigator: Navigator,
) : ViewModel() {
    private val _state = MutableStateFlow<SocialLoginState>(SocialLoginState.Idle)
    val state: StateFlow<SocialLoginState> = _state.asStateFlow()

    fun start() {
        val current = _state.value
        if (current is SocialLoginState.Working || current is SocialLoginState.RequestingCredential) return
        _state.value = SocialLoginState.Working
        pendingSocialLogin.clear()
        viewModelScope.launch {
            _state.value =
                try {
                    SocialLoginState.RequestingCredential(socialRepository.requestNonce())
                } catch (e: SocialException) {
                    failed(e.error)
                }
        }
    }

    fun onCredential(credential: SocialCredential) {
        if (_state.value !is SocialLoginState.RequestingCredential) return
        _state.value = SocialLoginState.Working
        viewModelScope.launch {
            try {
                logIn(credential.idToken)
            } catch (e: SocialException) {
                if (e.error == SocialError.EmailInUse) {
                    pendingSocialLogin.startLinking(credential.idToken)
                    _state.value = SocialLoginState.Idle
                    navigator.navigateToLogin()
                } else {
                    _state.value = failed(e.error)
                }
            }
        }
    }

    fun onSignInFailure(failure: SocialSignInFailure) {
        if (_state.value !is SocialLoginState.RequestingCredential) return
        _state.value =
            if (failure == SocialSignInFailure.Cancelled) {
                SocialLoginState.Idle
            } else {
                SocialLoginState.Failed(SocialLoginFailure.SignIn(failure))
            }
    }

    fun onFailureShown() {
        if (_state.value is SocialLoginState.Failed) _state.value = SocialLoginState.Idle
    }

    private suspend fun logIn(idToken: String) {
        when (val result = socialRepository.login(idToken)) {
            SocialLoginResult.Authenticated -> {
                loginCompletion.complete()
                _state.value = SocialLoginState.Idle
            }

            is SocialLoginResult.RegistrationRequired -> {
                pendingSocialLogin.startRegistration(idToken, result.suggestion)
                _state.value = SocialLoginState.Idle
                navigator.navigateToSocialRegistration()
            }
        }
    }

    private fun failed(error: SocialError) = SocialLoginState.Failed(SocialLoginFailure.Server(error))
}
