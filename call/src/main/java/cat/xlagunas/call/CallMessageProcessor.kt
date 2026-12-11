package cat.xlagunas.call

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import cat.xlagunas.core.di.ApplicationScope
import cat.xlagunas.core.navigation.ConferenceEntry
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.core.push.CallMessage
import cat.xlagunas.core.push.ChannelId
import cat.xlagunas.core.push.Message
import cat.xlagunas.core.push.MessageProcessor
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject

private val log = Logger.withTag("CallMessageProcessor")

class CallMessageProcessor
    @Inject
    constructor(
        private val context: Context,
        private val notificationManager: NotificationManagerCompat,
        @ChannelId private val channelId: String,
        @ApplicationScope private val scope: CoroutineScope,
    ) :
    MessageProcessor {
        @SuppressLint("CheckResult")
        override fun processMessage(message: Message) {
            scope.launch {
                val callId = extractRoomId((message as CallMessage).params)
                log.d("Processing Call push message for room $callId")
                startConference(callId)
            }
        }

        private fun startConference(callId: String) {
            createPriorityNotification(callId)
        }

        private fun createPriorityNotification(callId: String) {
            val notification =
                NotificationCompat.Builder(context, channelId)
                    .setContentText(context.getString(R.string.notification_message))
                    .setSmallIcon(android.R.drawable.ic_menu_call)
                    .addAction(generateAcceptAction(callId))
                    .build()
            notificationManager.notify(0, notification)
        }

        private fun generateAcceptAction(callId: String) =
            NotificationCompat.Action(
                android.R.drawable.ic_menu_call,
                context.getString(R.string.notification_action_btn),
                getConferenceIntent(callId),
            )

        private fun getConferenceIntent(callId: String) =
            PendingIntent.getActivity(
                context,
                1000,
                generateRoomIntent(callId),
                PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE,
            )

        private fun generateRoomIntent(callId: String): Intent {
            val intent =
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://viv.xlagunas.dev/conference")
                        .buildUpon()
                        .appendQueryParameter("roomId", callId)
                        .build(),
                )
            // Through the non-exported in-app entry: Accept is the user's consent, so the call joins
            // without the "Join call?" step that an external link gets.
            return intent
                .setClassName(context, ConferenceEntry.IN_APP_ENTRY_CLASS)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        private fun extractRoomId(jsonString: String): String {
            val root = HttpClientFactory.json.parseToJsonElement(jsonString).jsonObject
            return root.getValue("content").jsonObject.getValue("callId").jsonPrimitive.content
        }
    }
