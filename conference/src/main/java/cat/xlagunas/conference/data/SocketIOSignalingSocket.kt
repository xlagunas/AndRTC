package cat.xlagunas.conference.data

import cat.xlagunas.signaling.SignalingSocket
import co.touchlab.kermit.Logger
import io.socket.client.IO
import io.socket.client.Socket
import io.socket.emitter.Emitter
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

private val log = Logger.withTag("SocketIOSignalingSocket")

/** The Android [SignalingSocket]: the Java Socket.IO client over the app's OkHttp client. */
class SocketIOSignalingSocket(
    url: String,
    okHttpClient: OkHttpClient,
) : SignalingSocket {
    private val socket: Socket = IO.socket(url, socketOptions(okHttpClient))

    override val id: String?
        get() = socket.id()

    override fun connect() {
        log.d("Connecting Socket.IO instance")
        socket.connect()
    }

    override fun disconnect() {
        log.d("Disconnecting Socket.IO instance")
        socket.disconnect()
    }

    override fun emit(
        event: String,
        data: String,
    ) {
        socket.emit(event, data)
    }

    override fun on(
        event: String,
        listener: (String) -> Unit,
    ): SignalingSocket.Subscription {
        val socketListener = Emitter.Listener { args -> listener(args.first() as String) }
        socket.on(event, socketListener)
        return SignalingSocket.Subscription { socket.off(event, socketListener) }
    }

    override fun onConnected(listener: () -> Unit) {
        socket.on(Socket.EVENT_CONNECT) { listener() }
    }
}

internal fun socketOptions(okHttpClient: OkHttpClient): IO.Options {
    // Keeps the app's interceptors and dispatcher; engine.io long-polling needs a 1-minute read timeout.
    val socketClient = okHttpClient.newBuilder().readTimeout(1, TimeUnit.MINUTES).build()
    return IO.Options().apply {
        callFactory = socketClient
        webSocketFactory = socketClient
    }
}
