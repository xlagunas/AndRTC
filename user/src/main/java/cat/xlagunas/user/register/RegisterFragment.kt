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
import cat.xlagunas.core.OpenForTesting
import cat.xlagunas.core.common.displayMessage
import cat.xlagunas.core.common.viewModelProviderFactory
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.user.R
import co.touchlab.kermit.Logger
import kotlinx.coroutines.launch

private val log = Logger.withTag("RegisterFragment")

@OpenForTesting
class RegisterFragment : Fragment() {
    private lateinit var registerViewModel: RegisterViewModel

    private var lastUsername: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Created before the view so the first composition can read it.
        registerViewModel =
            ViewModelProvider(this, viewModelProviderFactory())
                .get(RegisterViewModel::class.java)
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                registerViewModel.registrationState.collect(::handleRegistration)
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
                    val state by registerViewModel.registrationState.collectAsState()
                    RegisterScreen(
                        state = state,
                        onRegister = { form ->
                            lastUsername = form.username
                            registerViewModel.register(RegisterUserConverter().toUser(form))
                        },
                        onBack = { requireActivity().onBackPressedDispatcher.onBackPressed() },
                    )
                }
            }
        }

    private fun handleRegistration(registrationState: RegistrationState) {
        when (registrationState) {
            is RegistrationError -> handleError(registrationState.message)
            is Success ->
                displayMessage(requireContext().getString(R.string.registration_successful, lastUsername))
            is RegistrationState.Idle, is RegistrationState.Loading -> return
        }
        registerViewModel.onRegistrationResultHandled()
    }

    private fun handleError(message: String?) {
        val errorMsg = "Error registering user $message"
        log.e(errorMsg)
        displayMessage(errorMsg)
    }
}
