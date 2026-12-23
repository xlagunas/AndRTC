package cat.xlagunas.push

import cat.xlagunas.core.push.MessageProcessor
import cat.xlagunas.core.push.MessageType
import co.touchlab.kermit.Logger
import dev.zacsweers.metro.Inject

private val log = Logger.withTag("PushMessageRouter")

/** Converts the data payload of an incoming push into a [cat.xlagunas.core.push.Message] and hands it to its processor. */
@Inject
class PushMessageRouter(
    private val messageConverter: MessageConverter,
    private val messageProcessors: Map<MessageType, () -> MessageProcessor>,
) {
    fun route(data: Map<String, String>) {
        val message = messageConverter.toMessage(data)
        if (message == null) {
            log.d("Invalid push message received, couldn't parse it.")
            return
        }
        messageProcessors[message.messageType]?.invoke()?.processMessage(message)
    }
}
