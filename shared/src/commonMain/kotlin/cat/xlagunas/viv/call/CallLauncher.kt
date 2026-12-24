package cat.xlagunas.viv.call

import cat.xlagunas.core.message.AppMessage
import cat.xlagunas.core.message.AppMessages

/** Starts a call to a contact, outside the UI: the same one for every UI of the platform. */
fun interface CallLauncher {
    fun start(
        contactId: Long,
        contactName: String,
        contactUsername: String,
        contactImageUrl: String?,
    )
}

/** The iPhone cannot call yet, and says so on the contacts home. */
class CallsUnavailable(private val appMessages: AppMessages) : CallLauncher {
    override fun start(
        contactId: Long,
        contactName: String,
        contactUsername: String,
        contactImageUrl: String?,
    ) = appMessages.post(AppMessage.CallsUnavailable)
}
