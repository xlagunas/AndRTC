package cat.xlagunas.user.auth

import assertk.assertThat
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.http.ReceivedRequest
import cat.xlagunas.test.utils.http.ok
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.request.header
import kotlinx.coroutines.test.runTest
import okhttp3.Request
import org.junit.After
import org.junit.Rule
import org.junit.Test

class AuthHeaderPluginTest {
    @get:Rule
    val backend = FakeBackend()

    private val store = AuthPreferenceDataStore(MapSettings())
    private var ktor: HttpClient? = null

    @After
    fun tearDown() {
        ktor?.close()
    }

    private fun interceptorPing(auth: String?) {
        val client = HttpClientFactory.okHttpClient(listOf(AuthHeaderInterceptor(store)))
        val request =
            Request.Builder().url(backend.url + "/ping").apply { auth?.let { header("Authorization", it) } }.build()
        client.newCall(request).execute().close()
    }

    private fun ktorClient(): HttpClient =
        HttpClientFactory.ktorClient(OkHttp.create(), backend.url) {
            install(AuthHeaderPlugin(store))
        }.also { ktor = it }

    private suspend fun callBoth(auth: String? = null): Pair<ReceivedRequest, ReceivedRequest> {
        backend.respondTo("GET", "/ping", ok())
        interceptorPing(auth)
        val interceptorRequest = backend.awaitRequest()
        ktorClient().get("ping") { auth?.let { header("Authorization", it) } }
        val ktorRequest = backend.awaitRequest()
        return ktorRequest to interceptorRequest
    }

    @Test
    fun givenToken_whenRequest_thenKtorSendsSameAuthHeaderAsInterceptor() =
        runTest {
            store.insertAuthToken("token-123")

            val (ktorRequest, interceptorRequest) = callBoth()

            assertThat(ktorRequest.header("Authorization")).isEqualTo("token-123")
            assertThat(ktorRequest.header("Authorization")).isEqualTo(interceptorRequest.header("Authorization"))
        }

    @Test
    fun givenNoToken_whenRequest_thenNoAuthHeader() =
        runTest {
            val (ktorRequest, interceptorRequest) = callBoth()

            assertThat(ktorRequest.header("Authorization")).isNull()
            assertThat(interceptorRequest.header("Authorization")).isNull()
        }

    @Test
    fun givenRequestWithAuthHeader_whenToken_thenExistingHeaderKept() =
        runTest {
            store.insertAuthToken("token-123")

            val (ktorRequest, interceptorRequest) = callBoth(auth = "other")

            assertThat(ktorRequest.header("Authorization")).isEqualTo("other")
            assertThat(interceptorRequest.header("Authorization")).isEqualTo("other")
            assertThat(ktorRequest.headers.entries.filter { it.key.equals("Authorization", true) }.flatMap { it.value }).hasSize(1)
            assertThat(interceptorRequest.headers.entries.filter { it.key.equals("Authorization", true) }.flatMap { it.value }).hasSize(1)
        }
}
