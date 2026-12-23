package cat.xlagunas.push

import cat.xlagunas.core.push.CallMessage
import cat.xlagunas.core.push.ContactMessage
import cat.xlagunas.core.push.MessageType.ACCEPT_CALL
import cat.xlagunas.core.push.MessageType.ACCEPT_FRIENDSHIP
import cat.xlagunas.core.push.MessageType.CREATE_CALL
import cat.xlagunas.core.push.MessageType.REJECT_CALL
import cat.xlagunas.core.push.MessageType.REJECT_FRIENDSHIP
import cat.xlagunas.core.push.MessageType.REQUEST_FRIENDSHIP
import cat.xlagunas.core.push.MessageType.valueOf
import co.touchlab.kermit.Logger
import dev.zacsweers.metro.Inject

private val log = Logger.withTag("MessageConverter")

@Inject
class MessageConverter {
    /** Reads the [data] payload of a push; null if it is not a message the app handles. */
    fun toMessage(data: Map<String, String>): cat.xlagunas.core.push.Message? {
        val messageKey = data["eventType"] ?: return null

        return try {
            when (valueOf(messageKey)) {
                CREATE_CALL -> {
                    val params = data["params"]
                    if (params == null) {
                        log.w("Missing params on push eventType $messageKey")
                        null
                    } else {
                        CallMessage(CREATE_CALL, params)
                    }
                }
                ACCEPT_CALL, REJECT_CALL -> {
                    log.w("Unsupported push eventType $messageKey")
                    null
                }
                REQUEST_FRIENDSHIP ->
                    ContactMessage(
                        REQUEST_FRIENDSHIP,
                    )
                ACCEPT_FRIENDSHIP ->
                    ContactMessage(
                        ACCEPT_FRIENDSHIP,
                    )
                REJECT_FRIENDSHIP ->
                    ContactMessage(
                        REJECT_FRIENDSHIP,
                    )
            }
        } catch (ex: IllegalArgumentException) {
            log.e("Invalid eventType received on push notification $messageKey")
            null
        }
    }
}
