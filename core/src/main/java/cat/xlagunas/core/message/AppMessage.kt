package cat.xlagunas.core.message

/** A one-off message for the user that is posted on one screen and shown on another. */
sealed interface AppMessage {
    /** Greets [username] on the contacts home after a successful login. */
    data class WelcomeBack(
        val username: String,
    ) : AppMessage
}
