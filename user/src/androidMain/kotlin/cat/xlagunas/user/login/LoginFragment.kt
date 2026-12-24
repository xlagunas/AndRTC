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
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

class LoginFragment : Fragment() {
    lateinit var loginViewModel: LoginViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Created before the view so the first composition can read it.
        loginViewModel = viewModel(LoginViewModel::class.java)
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                loginViewModel.loginState.collect(::handleLoginResult)
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View =
        ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                VivTheme {
                    val state by loginViewModel.loginState.collectAsState()
                    val linking by loginViewModel.linking.collectAsState()
                    LoginScreen(
                        state = state,
                        onLogin = loginViewModel::login,
                        onCreateAccount = { loginViewModel.navigateToRegistration() },
                        linking = linking,
                        onCancelLinking = loginViewModel::cancelLinking,
                    )
                }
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
