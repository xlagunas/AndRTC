package cat.xlagunas.conference.data

import cat.xlagunas.signaling.SignalingConnection
import co.touchlab.kermit.Logger
import io.socket.client.IO
import io.socket.client.Socket
import io.socket.emitter.Emitter
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.util.concurrent.TimeUnit

private val log = Logger.withTag("SocketIOConnection")

/** The Android [SignalingConnection]: the Java Socket.IO client over the app's OkHttp client. */
class SocketIOConnection(
    url: String,
    okHttpClient: OkHttpClient,
) : SignalingConnection {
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
    ): SignalingConnection.Subscription {
        val socketListener = Emitter.Listener { args -> listener(args.first() as String) }
        socket.on(event, socketListener)
        return SignalingConnection.Subscription { socket.off(event, socketListener) }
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
        webSocketFactory = answeringServerClose(socketClient)
    }
}

/**
 * OkHttp reports a WebSocket as closed only once the client answers the server's close, and the
 * Socket.IO client never does: it would notice a server shutdown (a deployment) about 45 s later, when
 * the ping times out. Answering at once makes it reconnect right away.
 */
internal fun answeringServerClose(factory: WebSocket.Factory) =
    WebSocket.Factory { request, listener ->
        factory.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onClosing(
                    webSocket: WebSocket,
                    code: Int,
                    reason: String,
                ) {
                    listener.onClosing(webSocket, code, reason)
                    webSocket.close(NORMAL_CLOSURE, null)
                }

                override fun onOpen(
                    webSocket: WebSocket,
                    response: Response,
                ) = listener.onOpen(webSocket, response)

                override fun onMessage(
                    webSocket: WebSocket,
                    text: String,
                ) = listener.onMessage(webSocket, text)

                override fun onMessage(
                    webSocket: WebSocket,
                    bytes: ByteString,
                ) = listener.onMessage(webSocket, bytes)

                override fun onClosed(
                    webSocket: WebSocket,
                    code: Int,
                    reason: String,
                ) = listener.onClosed(webSocket, code, reason)

                override fun onFailure(
                    webSocket: WebSocket,
                    t: Throwable,
                    response: Response?,
                ) = listener.onFailure(webSocket, t, response)
            },
        )
    }

private const val NORMAL_CLOSURE = 1000
