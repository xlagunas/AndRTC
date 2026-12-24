package cat.xlagunas.user.profile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import cat.xlagunas.core.notification.NotificationPermission
import cat.xlagunas.designsystem.components.VivMessages
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.logout_error
import cat.xlagunas.resources.retry
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

/** Connects [ProfileScreen] to its ViewModel. It offers no Google linking yet. */
@Composable
fun ProfileHost(
    viewModel: ProfileViewModel,
    messages: VivMessages,
    permission: NotificationPermission,
    onBack: () -> Unit,
) {
    val userState by viewModel.user.collectAsStateWithLifecycle()
    val logoutState by viewModel.logoutState.collectAsStateWithLifecycle()
    val notificationsOff by viewModel.notificationsOff.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    LaunchedEffect(viewModel, permission, lifecycle) {
        // Also when the person comes back from the system settings.
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            permission.refresh()
            viewModel.refreshNotifications()
        }
    }
    LaunchedEffect(logoutState) {
        if (logoutState != LogoutState.Error) return@LaunchedEffect
        messages.show(
            actionLabel = { getString(Res.string.retry) },
            onAction = viewModel::logout,
        ) { getString(Res.string.logout_error) }
        viewModel.onLogoutErrorShown()
    }
    ProfileScreen(
        userState = userState,
        logoutState = logoutState,
        notificationsOff = notificationsOff,
        onBack = onBack,
        onLogout = viewModel::logout,
        onOpenNotificationSettings = {
            // iOS shows no switch in its settings until the app has asked once.
            if (viewModel.canAskForNotifications()) {
                scope.launch {
                    permission.request()
                    viewModel.refreshNotifications()
                }
            } else {
                permission.openSettings()
            }
        },
        onLinkGoogle = null,
    )
}
