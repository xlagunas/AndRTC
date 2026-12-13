package cat.xlagunas.call

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import cat.xlagunas.core.call.RingingCall
import cat.xlagunas.core.di.ApplicationScope
import cat.xlagunas.core.navigation.ConferenceEntry
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.core.persistence.db.FriendDao
import cat.xlagunas.core.persistence.db.FriendEntity
import cat.xlagunas.core.push.CallMessage
import cat.xlagunas.core.push.ChannelId
import cat.xlagunas.core.push.Message
import cat.xlagunas.core.push.MessageProcessor
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import javax.inject.Inject

private val log = Logger.withTag("CallMessageProcessor")

class CallMessageProcessor
    @Inject
    constructor(
        private val context: Context,
        private val notificationManager: NotificationManagerCompat,
        @ChannelId private val channelId: String,
        @ApplicationScope private val scope: CoroutineScope,
        private val friendDao: FriendDao,
    ) :
    MessageProcessor {
        @SuppressLint("CheckResult")
        override fun processMessage(message: Message) {
            scope.launch {
                val params = HttpClientFactory.json.parseToJsonElement((message as CallMessage).params).jsonObject
                val callId = extractRoomId(params)
                log.d("Processing Call push message for room $callId")
                createPriorityNotification(callId, findCaller(params))
            }
        }

        /** The friend who is calling, or null when the push does not say or it cannot be looked up. */
        private suspend fun findCaller(params: JsonObject): FriendEntity? {
            val senderId = (params["senderId"] as? JsonPrimitive)?.longOrNull ?: return null
            return try {
                friendDao.findFriend(senderId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.w(e) { "Could not look up the caller" }
                null
            }
        }

        private fun createPriorityNotification(
            callId: String,
            caller: FriendEntity?,
        ) {
            val incomingCall = context.getString(R.string.notification_incoming_call)
            val builder =
                NotificationCompat.Builder(context, channelId)
                    .setSmallIcon(R.drawable.ic_notification_viv)
                    .setColor(ContextCompat.getColor(context, R.color.viv_rec))
                    .setCategory(NotificationCompat.CATEGORY_CALL)
                    .addAction(generateAcceptAction(callId))
            if (caller == null) {
                builder.setContentTitle(incomingCall)
            } else {
                builder
                    .setContentTitle(caller.name.ifBlank { caller.username })
                    .setContentText(incomingCall)
                    .setLargeIcon(callerAvatar(context, caller.name, caller.username))
            }
            notificationManager.notify(RingingCall.NOTIFICATION_ID, builder.build())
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

        private fun extractRoomId(params: JsonObject): String =
            params.getValue("content").jsonObject.getValue("callId").jsonPrimitive.content
    }
