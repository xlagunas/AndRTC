package cat.xlagunas.user.login

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import cat.xlagunas.core.common.displayMessage
import cat.xlagunas.core.common.viewModel
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.user.auth.message
import cat.xlagunas.user.social.SocialLoginState
import cat.xlagunas.user.social.SocialLoginViewModel
import cat.xlagunas.user.social.SocialSignInEffect
import cat.xlagunas.user.social.isReady
import cat.xlagunas.user.social.message
import cat.xlagunas.user.social.socialSignIn
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

class LoginFragment : Fragment() {
    lateinit var loginViewModel: LoginViewModel
    private lateinit var socialLoginViewModel: SocialLoginViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Created before the view so the first composition can read it.
        loginViewModel = viewModel(LoginViewModel::class.java)
        socialLoginViewModel = viewModel(SocialLoginViewModel::class.java)
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { socialLoginViewModel.state.collect(::handleSocialLogin) }
                loginViewModel.loginState.collect(::handleLoginResult)
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val signIn = socialSignIn()
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                VivTheme {
                    val state by loginViewModel.loginState.collectAsState()
                    val linking by loginViewModel.linking.collectAsState()
                    val social by socialLoginViewModel.state.collectAsState()
                    // Google for logging in, and again if the token to link expired.
                    SocialSignInEffect(
                        nonce = (social as? SocialLoginState.RequestingCredential)?.nonce,
                        signIn = signIn,
                        onCredential = socialLoginViewModel::onCredential,
                        onFailure = socialLoginViewModel::onSignInFailure,
                    )
                    SocialSignInEffect(
                        nonce = (state as? LoginState.RequestingCredential)?.nonce,
                        signIn = signIn,
                        onCredential = loginViewModel::onCredential,
                        onFailure = loginViewModel::onSignInFailure,
                    )
                    LoginScreen(
                        state = state,
                        onLogin = loginViewModel::login,
                        onCreateAccount = { loginViewModel.navigateToRegistration() },
                        linking = linking,
                        onCancelLinking = loginViewModel::cancelLinking,
                        onGoogle = socialLoginViewModel::start,
                        googleEnabled = social.isReady() && state != LoginState.Loading,
                        googleBusy = !social.isReady(),
                    )
                }
            }
        }
    }

    private suspend fun handleSocialLogin(state: SocialLoginState) {
        if (state is SocialLoginState.Failed) {
            displayMessage(getString(state.reason.message()))
            socialLoginViewModel.onFailureShown()
        }
    }

    private suspend fun handleLoginResult(loginState: LoginState) {
        when (loginState) {
            // The contacts home shows the welcome message (see AppMessages).
            is SuccessLoginState -> Unit
            is InvalidLoginState -> displayMessage(getString(loginState.error.message()))
            is LoginState.Idle, is LoginState.Loading, is LoginState.RequestingCredential -> return
        }
        loginViewModel.onLoginResultHandled()
    }
}
