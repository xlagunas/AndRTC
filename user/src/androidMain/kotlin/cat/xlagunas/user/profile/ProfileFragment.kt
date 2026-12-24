package cat.xlagunas.user.profile

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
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
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.logout_error
import cat.xlagunas.resources.retry
import cat.xlagunas.resources.social_linked
import cat.xlagunas.user.social.SocialSignInEffect
import cat.xlagunas.user.social.linkMessage
import cat.xlagunas.user.social.socialSignIn
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

class ProfileFragment : Fragment() {
    private lateinit var profileViewModel: ProfileViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Created before the view so the first composition can read it.
        profileViewModel = viewModel(ProfileViewModel::class.java)
    }

    override fun onStart() {
        super.onStart()
        // Also runs when the person comes back from the system settings.
        profileViewModel.refreshNotifications()
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { profileViewModel.linkState.collect(::onLinkState) }
                profileViewModel.logoutState.collect(::onLogoutState)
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
                    val userState by profileViewModel.user.collectAsState()
                    val logoutState by profileViewModel.logoutState.collectAsState()
                    val notificationsOff by profileViewModel.notificationsOff.collectAsState()
                    val linkState by profileViewModel.linkState.collectAsState()
                    SocialSignInEffect(
                        nonce = (linkState as? LinkState.RequestingCredential)?.nonce,
                        signIn = signIn,
                        onCredential = profileViewModel::onCredential,
                        onFailure = profileViewModel::onSignInFailure,
                    )
                    ProfileScreen(
                        userState = userState,
                        logoutState = logoutState,
                        notificationsOff = notificationsOff,
                        onBack = { requireActivity().onBackPressedDispatcher.onBackPressed() },
                        onLogout = { profileViewModel.logout() },
                        onOpenNotificationSettings = ::openNotificationSettings,
                        linkState = linkState,
                        onLinkGoogle = profileViewModel::linkGoogle,
                    )
                }
            }
        }
    }

    private fun openNotificationSettings() {
        val packageName = requireContext().packageName
        val intent =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            }
        startActivity(intent)
    }

    private suspend fun onLinkState(state: LinkState) {
        val message =
            when (state) {
                LinkState.Linked -> Res.string.social_linked
                is LinkState.Failed -> state.reason.linkMessage()
                else -> return
            }
        displayMessage(getString(message))
        profileViewModel.onLinkResultShown()
    }

    private suspend fun onLogoutState(state: LogoutState) {
        if (state != LogoutState.Error) return
        displayMessage(getString(Res.string.logout_error), getString(Res.string.retry)) {
            profileViewModel.logout()
        }
        profileViewModel.onLogoutErrorShown()
    }
}
