package cat.xlagunas.viv.notification

import cat.xlagunas.core.notification.NotificationAccess
import cat.xlagunas.core.notification.NotificationPermission
import co.touchlab.kermit.Logger
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenNotificationSettingsURLString
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNAuthorizationStatus
import platform.UserNotifications.UNAuthorizationStatusDenied
import platform.UserNotifications.UNAuthorizationStatusNotDetermined
import platform.UserNotifications.UNUserNotificationCenter
import kotlin.concurrent.Volatile
import kotlin.coroutines.resume

private val log = Logger.withTag("IosNotificationAccess")

internal data class Access(
    val enabled: Boolean,
    val needsPermission: Boolean,
)

internal fun accessFor(status: UNAuthorizationStatus): Access =
    when (status) {
        UNAuthorizationStatusNotDetermined -> Access(enabled = false, needsPermission = true)
        // iOS never asks twice: only the settings can change it.
        UNAuthorizationStatusDenied -> Access(enabled = false, needsPermission = false)
        else -> Access(enabled = true, needsPermission = false)
    }

/** iOS only answers asynchronously, so this keeps the last answer: [refresh] it before relying on it. */
class IosNotificationAccess : NotificationAccess, NotificationPermission {
    // Until the first answer, nothing to ask and nothing to warn about.
    @Volatile
    private var access = Access(enabled = true, needsPermission = false)

    override fun areEnabled(): Boolean = access.enabled

    override fun needsPermission(): Boolean = access.needsPermission

    override suspend fun refresh() {
        val status =
            suspendCancellableCoroutine { continuation ->
                UNUserNotificationCenter.currentNotificationCenter().getNotificationSettingsWithCompletionHandler { settings ->
                    continuation.resume(settings?.authorizationStatus ?: UNAuthorizationStatusNotDetermined)
                }
            }
        access = accessFor(status)
    }

    override suspend fun request() {
        val options = UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge
        suspendCancellableCoroutine { continuation ->
            UNUserNotificationCenter.currentNotificationCenter().requestAuthorizationWithOptions(options) { _, error ->
                if (error != null) log.w("Error asking for notifications: ${error.localizedDescription}")
                continuation.resume(Unit)
            }
        }
        refresh()
    }

    override fun openSettings() {
        val url = NSURL.URLWithString(UIApplicationOpenNotificationSettingsURLString) ?: return
        UIApplication.sharedApplication.openURL(url, emptyMap<Any?, Any>(), null)
    }
}
