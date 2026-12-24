package cat.xlagunas.user.notifications

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import cat.xlagunas.core.notification.NotificationPermission
import kotlinx.coroutines.launch

/** Connects [NotificationsScreen] to its ViewModel and to the system's question. */
@Composable
fun NotificationsHost(
    viewModel: NotificationsViewModel,
    permission: NotificationPermission,
) {
    val scope = rememberCoroutineScope()
    NotificationsScreen(
        onAllow = {
            if (viewModel.startRequest()) {
                scope.launch {
                    try {
                        permission.request()
                    } finally {
                        viewModel.onRequestFinished()
                    }
                    viewModel.onAnswered()
                }
            }
        },
        onNotNow = viewModel::onAnswered,
    )
}
