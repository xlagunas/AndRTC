package cat.xlagunas.conference.data

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.startsWith
import cat.xlagunas.test.utils.StateRecorder
import okhttp3.Call
import okhttp3.OkHttpClient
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
}
