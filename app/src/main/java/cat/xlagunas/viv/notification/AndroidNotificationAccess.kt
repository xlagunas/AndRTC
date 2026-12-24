package cat.xlagunas.viv.notification

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import cat.xlagunas.core.notification.NotificationAccess

class AndroidNotificationAccess(
    private val context: Context,
    private val notificationManager: NotificationManagerCompat,
    private val callsChannelId: String,
) : NotificationAccess {
    override fun areEnabled(): Boolean = notificationManager.areNotificationsEnabled() && !isCallsChannelOff()

    // Android 12 and earlier have no runtime permission: notifications start turned on.
    override fun needsPermission(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    // The compat manager answers null for a missing channel, and always before Android 8.
    private fun isCallsChannelOff(): Boolean =
        notificationManager.getNotificationChannelCompat(callsChannelId)?.importance == NotificationManagerCompat.IMPORTANCE_NONE
}
