package cat.xlagunas.signaling

/**
 * Socket fake that behaves like a Socket.IO client: the id exists only while connected and changes on
 * every connection, and an incoming event reaches only the listeners registered when it arrives.
 */
class FakeSignalingConnection : SignalingConnection {
    data class Sent(val event: String, val data: String, val socketId: String?)

    private val listeners = mutableListOf<Pair<String, (String) -> Unit>>()
    private val connectionListeners = mutableListOf<() -> Unit>()
    val sent = mutableListOf<Sent>()

    var connectRequests = 0
        private set

    override var id: String? = null
        private set

    val listenerCount: Int get() = listeners.size

    fun sentData(event: String): List<String> = sent.filter { it.event == event }.map { it.data }

    /** The connection is established, for the first time or again, with the id the server gave it. */
    fun connected(id: String) {
        this.id = id
        connectionListeners.forEach { it() }
    }

    fun connectionLost() {
        id = null
    }

    fun receive(
        event: String,
        data: String,
    ) {
        listeners.filter { it.first == event }.forEach { it.second(data) }
    }

    override fun connect() {
        connectRequests++
    }

    override fun disconnect() {
        id = null
    }

    override fun emit(
        event: String,
        data: String,
    ) {
        sent += Sent(event, data, id)
    }

    override fun on(
        event: String,
        listener: (String) -> Unit,
    ): SignalingConnection.Subscription {
        val entry = event to listener
        listeners += entry
        return SignalingConnection.Subscription { listeners -= entry }
    }

    override fun onConnected(listener: () -> Unit) {
        connectionListeners += listener
    }
}
