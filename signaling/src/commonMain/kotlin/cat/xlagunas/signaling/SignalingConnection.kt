package cat.xlagunas.signaling

/**
 * The connection to the signaling server, implemented on each platform with its Socket.IO client.
 * Callbacks instead of `Flow`, so it can also be implemented in Swift.
 */
interface SignalingConnection {
    /** The id the server gave to the current connection, or null while disconnected. It changes on every connection. */
    val id: String?

    /** Starts connecting, and reconnects by itself when the connection is lost. */
    fun connect()

    /** Closes the connection for good; it does not reconnect. */
    fun disconnect()

    /** Sends an event. While disconnected after a lost connection, it is sent once reconnected. */
    fun emit(
        event: String,
        data: String,
    )

    /** Calls [listener] with the data of every [event] received, until the subscription is cancelled. */
    fun on(
        event: String,
        listener: (String) -> Unit,
    ): Subscription

    /** Calls [listener] on every connection, the first one included, when [id] is already available. */
    fun onConnected(listener: () -> Unit)

    fun interface Subscription {
        fun cancel()
    }
}
