package cat.xlagunas.call

import cat.xlagunas.core.di.ApplicationScope
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.core.persistence.db.FriendDao
import cat.xlagunas.core.persistence.db.FriendEntity
import cat.xlagunas.core.push.CallMessage
import cat.xlagunas.core.push.Message
import cat.xlagunas.core.push.MessageProcessor
import co.touchlab.kermit.Logger
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

private val log = Logger.withTag("CallMessageProcessor")

/** Reads an incoming-call push, looks up who is calling and shows the call. */
@Inject
class CallMessageProcessor(
    private val notifier: IncomingCallNotifier,
    @ApplicationScope private val scope: CoroutineScope,
    private val friendDao: FriendDao,
) : MessageProcessor {
    override fun processMessage(message: Message) {
        scope.launch {
            val params = parseParams((message as CallMessage).params)
            val callId = params?.let(::extractRoomId)
            if (callId == null) {
                log.w("Ignoring a call push without a room")
                return@launch
            }
            log.d("Processing Call push message for room $callId")
            notifier.showIncomingCall(callId, findCaller(params))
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

    private fun parseParams(params: String): JsonObject? =
        try {
            HttpClientFactory.json.parseToJsonElement(params) as? JsonObject
        } catch (e: SerializationException) {
            log.w(e) { "Malformed call push params" }
            null
        }

    private fun extractRoomId(params: JsonObject): String? {
        val content = params["content"] as? JsonObject
        return (content?.get("callId") as? JsonPrimitive)?.contentOrNull
    }
}
