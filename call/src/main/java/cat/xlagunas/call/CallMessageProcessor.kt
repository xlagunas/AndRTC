package cat.xlagunas.call

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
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
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.notification_answer
import cat.xlagunas.resources.notification_decline
import cat.xlagunas.resources.notification_incoming_call
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import org.jetbrains.compose.resources.getString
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

        private suspend fun createPriorityNotification(
            callId: String,
            caller: FriendEntity?,
        ) {
            val incomingCall = getString(Res.string.notification_incoming_call)
            val builder =
                NotificationCompat.Builder(context, channelId)
                    .setSmallIcon(R.drawable.ic_notification_viv)
                    .setColor(ContextCompat.getColor(context, R.color.viv_rec))
                    .setCategory(NotificationCompat.CATEGORY_CALL)
                    .setTimeoutAfter(RingingCall.TIMEOUT.inWholeMilliseconds)
                    .addAction(generateDeclineAction())
                    .addAction(generateAnswerAction(callId))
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

        private suspend fun generateDeclineAction() =
            NotificationCompat.Action(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(Res.string.notification_decline),
                getDeclineIntent(),
            )

        private fun getDeclineIntent() =
            PendingIntent.getBroadcast(
                context,
                1001,
                Intent(context, DeclineCallReceiver::class.java),
                PendingIntent.FLAG_IMMUTABLE,
            )

        private suspend fun generateAnswerAction(callId: String) =
            NotificationCompat.Action(
                android.R.drawable.ic_menu_call,
                answerTitle(),
                getConferenceIntent(callId),
            )

        /** "Answer" in the brand red. */
        private suspend fun answerTitle(): CharSequence =
            SpannableString(getString(Res.string.notification_answer)).apply {
                setSpan(
                    ForegroundColorSpan(ContextCompat.getColor(context, R.color.viv_rec)),
                    0,
                    length,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
            }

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
            // Through the non-exported in-app entry: Answer is the user's consent, so the call joins
            // without the "Join call?" step that an external link gets.
            return intent
                .setClassName(context, ConferenceEntry.IN_APP_ENTRY_CLASS)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        private fun extractRoomId(params: JsonObject): String =
            params.getValue("content").jsonObject.getValue("callId").jsonPrimitive.content
    }
