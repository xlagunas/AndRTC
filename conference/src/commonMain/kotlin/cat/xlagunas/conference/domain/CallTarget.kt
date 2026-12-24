package cat.xlagunas.conference.domain

/** The person called in an outgoing call: [name] is shown, [username] keys the avatar and [imageUrl] is its picture. */
data class CallContact(
    val id: Long,
    val name: String,
    val username: String,
    val imageUrl: String? = null,
)

/** What the conference screen opens for. */
sealed interface CallTarget {
    /** Joining a call someone else created, from its room. */
    data class Incoming(val roomId: String) : CallTarget

    /** Calling [contact]: the screen creates the call first. */
    data class Outgoing(val contact: CallContact) : CallTarget
}
