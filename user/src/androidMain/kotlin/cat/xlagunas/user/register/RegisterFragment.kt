package cat.xlagunas.user.register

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
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import cat.xlagunas.core.common.displayMessage
import cat.xlagunas.core.common.viewModel
import cat.xlagunas.core.common.viewModelProviderFactory
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.registration_successful
import cat.xlagunas.user.auth.message
import cat.xlagunas.user.social.SocialLoginState
import cat.xlagunas.user.social.SocialLoginViewModel
import cat.xlagunas.user.social.SocialSignInEffect
import cat.xlagunas.user.social.isReady
import cat.xlagunas.user.social.message
import cat.xlagunas.user.social.socialSignIn
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

class RegisterFragment : Fragment() {
    private lateinit var registerViewModel: RegisterViewModel
    private lateinit var socialLoginViewModel: SocialLoginViewModel

    private var lastUsername: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Created before the view so the first composition can read it.
        registerViewModel =
            ViewModelProvider(this, viewModelProviderFactory())
                .get(RegisterViewModel::class.java)
        socialLoginViewModel = viewModel(SocialLoginViewModel::class.java)
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { socialLoginViewModel.state.collect(::handleSocialLogin) }
                registerViewModel.registrationState.collect(::handleRegistration)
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
                    val state by registerViewModel.registrationState.collectAsState()
                    val social by socialLoginViewModel.state.collectAsState()
                    SocialSignInEffect(
                        nonce = (social as? SocialLoginState.RequestingCredential)?.nonce,
                        signIn = signIn,
                        onCredential = socialLoginViewModel::onCredential,
                        onFailure = socialLoginViewModel::onSignInFailure,
                    )
                    RegisterScreen(
                        state = state,
                        onRegister = { form ->
                            lastUsername = form.username
                            registerViewModel.register(RegisterUserConverter().toUser(form))
                        },
                        onBack = { requireActivity().onBackPressedDispatcher.onBackPressed() },
                        onGoogle = socialLoginViewModel::start,
                        googleEnabled = social.isReady() && state != RegistrationState.Loading,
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

    private suspend fun handleRegistration(registrationState: RegistrationState) {
        when (registrationState) {
            is RegistrationError -> displayMessage(getString(registrationState.error.message()))
            is Success ->
                displayMessage(getString(Res.string.registration_successful, lastUsername))
            is RegistrationState.Idle, is RegistrationState.Loading -> return
        }
        registerViewModel.onRegistrationResultHandled()
    }
}
