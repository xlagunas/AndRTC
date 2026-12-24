@file:OptIn(ExperimentalForeignApi::class)

package cat.xlagunas.viv.di

import assertk.assertThat
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import cat.xlagunas.test.utils.InMemoryKeyValueStore
import cat.xlagunas.user.auth.AuthPreferenceDataStore
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.request.get
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.value
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import platform.posix.AF_INET
import platform.posix.SOCK_STREAM
import platform.posix.bind
import platform.posix.close
import platform.posix.getsockname
import platform.posix.listen
import platform.posix.sockaddr_in
import platform.posix.socket
import platform.posix.socklen_tVar
import kotlin.test.Test
import kotlin.time.Duration.Companion.seconds

class IosHttpClientTest {
    // Contacts waits for the refresh before it shows the stored list, so a silent server must not hold it.
    @Test
    fun givenServerThatNeverAnswers_whenGet_thenFailsSoon() {
        val server = socket(AF_INET, SOCK_STREAM, 0)
        val client =
            iosHttpClient(AuthPreferenceDataStore(InMemoryKeyValueStore()), "http://127.0.0.1:${listenOnFreePort(server)}", 1.seconds)
        try {
            val failure =
                runBlocking {
                    withTimeoutOrNull(8.seconds) { runCatching { client.get("friends") }.exceptionOrNull() }
                }

            assertThat(failure).isNotNull().isInstanceOf<SocketTimeoutException>()
        } finally {
            client.close()
            close(server)
        }
    }

    /** The system completes the connections by itself; nobody reads them. */
    private fun listenOnFreePort(server: Int): Int =
        memScoped {
            val address = alloc<sockaddr_in>()
            address.sin_family = AF_INET.toUByte()
            address.sin_addr.s_addr = 0x0100007Fu // 127.0.0.1
            check(bind(server, address.ptr.reinterpret(), sizeOf<sockaddr_in>().toUInt()) == 0)
            check(listen(server, 8) == 0)
            val size = alloc<socklen_tVar>()
            size.value = sizeOf<sockaddr_in>().toUInt()
            check(getsockname(server, address.ptr.reinterpret(), size.ptr) == 0)
            val port = address.sin_port.toInt()
            ((port and 0xFF) shl 8) or (port shr 8)
        }
}
