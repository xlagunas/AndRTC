package cat.xlagunas.user.social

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
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

class SocialRegisterFragment : Fragment() {
    private lateinit var viewModel: SocialRegisterViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Created before the view so the first composition can read it.
        viewModel = viewModel(SocialRegisterViewModel::class.java)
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
                    val state by viewModel.state.collectAsState()
                    SocialSignInEffect(
                        nonce = (state.step as? SocialLoginState.RequestingCredential)?.nonce,
                        signIn = signIn,
                        onCredential = viewModel::onCredential,
                        onFailure = viewModel::onSignInFailure,
                    )
                    SocialRegisterScreen(
                        state = state,
                        onRegister = viewModel::register,
                        onHaveAccount = viewModel::haveAccount,
                        onBack = { requireActivity().onBackPressedDispatcher.onBackPressed() },
                    )
                }
            }
        }
    }

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?,
    ) {
        super.onViewCreated(view, savedInstanceState)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    val step = state.step
                    if (step is SocialLoginState.Failed) {
                        displayMessage(getString(step.reason.message()))
                        viewModel.onFailureShown()
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Only now can the navigator navigate, if there is nothing to register after a process death.
        viewModel.onScreenShown()
    }
}
