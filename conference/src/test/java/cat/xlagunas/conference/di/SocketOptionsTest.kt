package cat.xlagunas.conference.di

import assertk.assertThat
import assertk.assertions.startsWith
import cat.xlagunas.signaling.data.createSocket
import cat.xlagunas.test.utils.StateRecorder
import okhttp3.OkHttpClient
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class SocketOptionsTest {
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
        val socket = createSocket("http://socket.test", ConferenceModule().provideSocketOptions(client))

        socket.connect()
        val url = seen.awaitCount(1).first()
        socket.close()
        seen.close()

        assertThat(url).startsWith("http://socket.test/socket.io/")
    }
}
