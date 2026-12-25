package cat.xlagunas.viv.call

/** Starts a call to a contact, outside the UI: the same one for every UI of the platform. */
fun interface CallLauncher {
    fun start(
        contactId: Long,
        contactName: String,
        contactUsername: String,
        contactImageUrl: String?,
    )
}
