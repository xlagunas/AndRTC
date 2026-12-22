package cat.xlagunas.viv.dagger

import cat.xlagunas.test.utils.StateRecorder
import cat.xlagunas.test.utils.http.fixture
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketAddress
import java.net.URI
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread
import kotlin.time.Duration.Companion.seconds

/**
 * An HTTP proxy on localhost that stands in for the whole network: every request of the real graph
 * ends here, is recorded and gets canned JSON. Nothing is ever forwarded. HTTPS tunnels are
 * recorded and refused.
 */
class RecordingHttpProxy : AutoCloseable {
    data class Request(
        val method: String,
        val uri: String,
        val authorization: String?,
        val body: String,
    )

    private val received = StateRecorder<Request>()
    private val server = ServerSocket(0, BACKLOG, InetAddress.getByName("127.0.0.1"))
    private val accepted = CopyOnWriteArrayList<Socket>()

    val selector: ProxySelector =
        object : ProxySelector() {
            private val proxy = Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", server.localPort))

            override fun select(uri: URI?): List<Proxy> = listOf(proxy)

            override fun connectFailed(
                uri: URI?,
                address: SocketAddress?,
                failure: IOException?,
            ) = Unit
        }

    init {
        thread(isDaemon = true, name = "RecordingHttpProxy") {
            while (!server.isClosed) {
                val socket =
                    try {
                        server.accept()
                    } catch (e: IOException) {
                        break
                    }
                accepted.add(socket)
                thread(isDaemon = true) { serve(socket) }
            }
        }
    }

    /** The first recorded request whose URI ends with [path], failing if none arrives in time. */
    fun awaitRequest(path: String): Request = received.awaitValue(TIMEOUT) { it.uri.endsWith(path) }

    override fun close() {
        server.close()
        accepted.forEach { it.close() }
    }

    private fun serve(socket: Socket) {
        try {
            socket.use(::answer)
        } catch (e: IOException) {
            // The client went away or close() cut the connection; a test waiting for it times out.
        } finally {
            accepted.remove(socket)
        }
    }

    private fun answer(socket: Socket) {
        socket.soTimeout = TIMEOUT.inWholeMilliseconds.toInt()
        val input = socket.getInputStream().buffered()
        val (method, uri) = input.readLine().split(' ').takeIf { it.size > 1 } ?: return
        val headers =
            generateSequence { input.readLine().takeIf { it.isNotEmpty() } }
                .associate { it.substringBefore(':').lowercase() to it.substringAfter(':').trim() }
        // Read the body before answering, so the client never sees a reset while still sending it.
        val length = headers["content-length"]?.toInt() ?: 0
        val sent = ByteArray(length) { input.read().toByte() }.decodeToString()
        received.record(Request(method, uri, headers["authorization"], sent))

        val body = responseFor(method, uri)
        val status = if (body == null) "502 Bad Gateway" else "200 OK"
        val bytes = body.orEmpty().toByteArray()
        socket.getOutputStream().apply {
            write(
                (
                    "HTTP/1.1 $status\r\nContent-Type: application/json\r\n" +
                        "Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                ).toByteArray(),
            )
            write(bytes)
            flush()
        }
    }

    private fun responseFor(
        method: String,
        uri: String,
    ): String? =
        when {
            method == "POST" && uri.endsWith("/auth") -> fixture("user/auth_token.json")
            method == "GET" && uri.endsWith("/user/") -> fixture("user/user_anna.json")
            method == "GET" && uri.endsWith("/contact/list") -> fixture("push/contact_list.json")
            method == "PUT" && uri.endsWith("/token/") -> "{}"
            else -> null
        }

    private fun InputStream.readLine(): String {
        val line = StringBuilder()
        while (true) {
            val next = read()
            if (next == -1 || next == '\n'.code) return line.toString().trimEnd('\r')
            line.append(next.toChar())
        }
    }

    private companion object {
        const val BACKLOG = 16
        val TIMEOUT = 10.seconds
    }
}
