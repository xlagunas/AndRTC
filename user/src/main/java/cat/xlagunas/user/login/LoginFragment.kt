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
import cat.xlagunas.core.OpenForTesting
import cat.xlagunas.core.common.displayMessage
import cat.xlagunas.core.common.viewModel
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.user.R
import kotlinx.coroutines.launch

@OpenForTesting
class LoginFragment : Fragment() {
    lateinit var loginViewModel: LoginViewModel

    private var lastUsername: String = ""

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
                    LoginScreen(
                        state = state,
                        onLogin = { username, password ->
                            lastUsername = username
                            loginViewModel.login(username, password)
                        },
                        onCreateAccount = { loginViewModel.navigateToRegistration() },
                    )
                }
            }
        }

    private fun handleLoginResult(loginState: LoginState) {
        when (loginState) {
            is SuccessLoginState ->
                displayMessage(requireContext().getString(R.string.login_successful, lastUsername))
            is InvalidLoginState -> displayMessage(loginState.errorMessage)
            is LoginState.Idle, is LoginState.Loading -> return
        }
        loginViewModel.onLoginResultHandled()
    }
}
