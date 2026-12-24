package cat.xlagunas.user.notifications

import android.Manifest
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withResumed
import cat.xlagunas.core.common.viewModel
import cat.xlagunas.designsystem.theme.VivTheme
import kotlinx.coroutines.launch

class NotificationsFragment : Fragment() {
    private lateinit var notificationsViewModel: NotificationsViewModel

    // Registered with the Fragment, so an answer given while it was recreated still arrives.
    private val permissionRequest =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            // The answer arrives before the activity resumes, and until then the Navigator has no
            // activity to navigate in and ignores the request.
            lifecycleScope.launch { withResumed { notificationsViewModel.onAnswered() } }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        notificationsViewModel = viewModel(NotificationsViewModel::class.java)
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
                    NotificationsScreen(
                        // Only shown where the permission exists (NotificationAccess.needsPermission).
                        onAllow = { permissionRequest.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        onNotNow = { notificationsViewModel.onAnswered() },
                    )
                }
            }
        }
}
