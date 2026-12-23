package cat.xlagunas.core.call

import android.content.Context
import androidx.core.app.NotificationManagerCompat

/** Removes the incoming call notification, if one is showing. */
fun dismissIncomingCallNotification(context: Context) {
    NotificationManagerCompat.from(context).cancel(RingingCall.NOTIFICATION_ID)
}
