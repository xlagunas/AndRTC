package cat.xlagunas.push

import cat.xlagunas.core.push.MessageProcessor
import cat.xlagunas.core.push.MessageType
import co.touchlab.kermit.Logger
import com.google.firebase.messaging.RemoteMessage
import dev.zacsweers.metro.Inject

private val log = Logger.withTag("PushMessageRouter")

/** Converts an incoming push into a [cat.xlagunas.core.push.Message] and hands it to its processor. */
@Inject
class PushMessageRouter(
    private val messageConverter: MessageConverter,
    private val messageProcessors: Map<MessageType, () -> MessageProcessor>,
) {
    fun route(remoteMessage: RemoteMessage) {
        val message = messageConverter.toMessage(remoteMessage)
        if (message == null) {
            log.d("Invalid push message received, couldn't parse it.")
            return
        }
        messageProcessors[message.messageType]?.invoke()?.processMessage(message)
    }
}
