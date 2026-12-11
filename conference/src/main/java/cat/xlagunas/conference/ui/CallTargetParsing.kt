package cat.xlagunas.conference.ui

import cat.xlagunas.conference.domain.CallContact
import cat.xlagunas.conference.domain.CallTarget

/**
 * What the screen was opened for: a [roomId] (the incoming deep link) wins; otherwise an outgoing
 * call needs every contact value. Null when neither is complete.
 */
internal fun callTargetFrom(
    roomId: String?,
    contactId: Long?,
    contactName: String?,
    contactUsername: String?,
): CallTarget? =
    when {
        roomId != null -> CallTarget.Incoming(roomId)
        contactId != null && contactName != null && contactUsername != null ->
            CallTarget.Outgoing(CallContact(contactId, contactName, contactUsername))
        else -> null
    }
