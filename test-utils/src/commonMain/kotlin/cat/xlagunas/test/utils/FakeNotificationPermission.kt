package cat.xlagunas.test.utils

import cat.xlagunas.core.notification.NotificationPermission

/** Counts what the UI asks for; [onRefresh] and [onRequest] can suspend or change a [FakeNotificationAccess]. */
class FakeNotificationPermission(
    var onRefresh: suspend () -> Unit = {},
    var onRequest: suspend () -> Unit = {},
) : NotificationPermission {
    var requests = 0
        private set
    var settingsOpened = 0
        private set

    override suspend fun refresh() = onRefresh()

    override suspend fun request() {
        requests++
        onRequest()
    }

    override fun openSettings() {
        settingsOpened++
    }
}
