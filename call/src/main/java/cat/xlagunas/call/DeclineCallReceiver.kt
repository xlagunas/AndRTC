package cat.xlagunas.call

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import cat.xlagunas.core.call.dismissIncomingCallNotification

/** The notification's Decline action: it only dismisses, nothing is sent and no screen opens. */
class DeclineCallReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        dismissIncomingCallNotification(context)
    }
}
