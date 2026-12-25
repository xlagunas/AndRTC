package cat.xlagunas.core.message

/** A one-off message for the user that is posted on one screen and shown on another. */
sealed interface AppMessage {
    /** Greets [username] on the contacts home after a successful login. */
    data class WelcomeBack(
        val username: String,
    ) : AppMessage

    /** Shown instead of the welcome message after logging in to link Google. */
    data object GoogleLinked : AppMessage

    data object GoogleNotLinked : AppMessage

    /** Answers a tap on Call where the app cannot call yet. */
    data object CallsUnavailable : AppMessage
}
