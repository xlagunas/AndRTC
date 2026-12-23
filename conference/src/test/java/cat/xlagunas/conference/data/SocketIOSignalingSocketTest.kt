package cat.xlagunas.conference.data

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.startsWith
import cat.xlagunas.test.utils.StateRecorder
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class SocketIOSignalingSocketTest {
    @Test
    fun givenAppClient_whenSocketConnects_thenTransportUsesIt() {
        val seen = StateRecorder<String>()
        val client =
            OkHttpClient.Builder()
                .addInterceptor { chain ->
                    seen.record(chain.request().url.toString())
                    throw IOException("stop")
                }
                .build()
        val socket = SocketIOSignalingSocket("http://socket.test", client)

        val url =
            try {
                socket.connect()
                seen.awaitCount(1).first()
            } finally {
                socket.disconnect()
                seen.close()
            }

        assertThat(url).startsWith("http://socket.test/socket.io/")
    }

    @Test
    fun givenAppClientWithShortTimeout_whenSocketOptionsProvided_thenCallFactoryReadTimeoutIsOneMinute() {
        val client = OkHttpClient.Builder().readTimeout(10, java.util.concurrent.TimeUnit.SECONDS).build()

        val options = socketOptions(client)

        val callFactory: Call.Factory = options.callFactory
        assertThat((callFactory as OkHttpClient).readTimeoutMillis).isEqualTo(60_000)
    }

    @Test
    fun givenAnOpenWebSocket_whenTheServerCloses_thenTheCloseIsAnswered() {
        val webSocket = FakeWebSocket()
        lateinit var socketListener: WebSocketListener
        val factory =
            answeringServerClose { _, listener ->
                socketListener = listener
                webSocket
            }
        val messages = mutableListOf<String>()
        val listener =
            object : WebSocketListener() {
                override fun onMessage(
                    webSocket: WebSocket,
                    text: String,
                ) {
                    messages += text
                }
            }
        factory.newWebSocket(Request.Builder().url("http://socket.test").build(), listener)

        socketListener.onMessage(webSocket, "hello")
        assertThat(webSocket.closeCodes).isEmpty()
        // 1005: the server sent no code, which a client is not allowed to send back.
        socketListener.onClosing(webSocket, 1005, "")

        assertThat(messages).containsExactly("hello")
        assertThat(webSocket.closeCodes).containsExactly(1000)
    }

    private class FakeWebSocket : WebSocket {
        val closeCodes = mutableListOf<Int>()

        override fun close(
            code: Int,
            reason: String?,
        ): Boolean = closeCodes.add(code)

        override fun cancel() = Unit

        override fun queueSize(): Long = 0

        override fun request(): Request = Request.Builder().url("http://socket.test").build()

        override fun send(text: String): Boolean = true

        override fun send(bytes: ByteString): Boolean = true
    }
}
