package cat.xlagunas.test.utils

import cat.xlagunas.core.notification.NotificationAccess

/** By default notifications work and there is nothing to ask for. */
class FakeNotificationAccess(
    var enabled: Boolean = true,
    var permissionNeeded: Boolean = false,
) : NotificationAccess {
    override fun areEnabled(): Boolean = enabled

    override fun needsPermission(): Boolean = permissionNeeded
}
