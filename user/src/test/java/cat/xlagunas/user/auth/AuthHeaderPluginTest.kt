package cat.xlagunas.user.auth

import assertk.assertThat
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.http.ReceivedRequest
import cat.xlagunas.test.utils.http.ok
import com.google.gson.Gson
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.request.header
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import retrofit2.http.GET
import retrofit2.http.Header

class AuthHeaderPluginTest {
    private interface PingApi {
        @GET("ping")
        suspend fun ping(
            @Header("Authorization") auth: String? = null,
        )
    }

    @get:Rule
    val backend = FakeBackend()

    private val store = AuthPreferenceDataStore(MapSettings())
    private var ktor: HttpClient? = null

    @After
    fun tearDown() {
        ktor?.close()
    }

    private fun retrofitApi(): PingApi =
        HttpClientFactory.retrofit(
            backend.url + "/",
            HttpClientFactory.okHttpClient(listOf(AuthHeaderInterceptor(store))),
            Gson(),
        ).create(PingApi::class.java)

    private fun ktorClient(): HttpClient =
        HttpClientFactory.ktorClient(OkHttp.create(), backend.url) {
            install(AuthHeaderPlugin(store))
        }.also { ktor = it }

    private suspend fun callBoth(auth: String? = null): Pair<ReceivedRequest, ReceivedRequest> {
        backend.respondTo("GET", "/ping", ok())
        retrofitApi().ping(auth)
        val retrofitRequest = backend.awaitRequest()
        ktorClient().get("ping") { auth?.let { header("Authorization", it) } }
        val ktorRequest = backend.awaitRequest()
        return ktorRequest to retrofitRequest
    }

    @Test
    fun givenToken_whenRequest_thenKtorSendsSameAuthHeaderAsInterceptor() =
        runTest {
            store.insertAuthToken("token-123")

            val (ktorRequest, retrofitRequest) = callBoth()

            assertThat(ktorRequest.header("Authorization")).isEqualTo("token-123")
            assertThat(ktorRequest.header("Authorization")).isEqualTo(retrofitRequest.header("Authorization"))
        }

    @Test
    fun givenNoToken_whenRequest_thenNoAuthHeader() =
        runTest {
            val (ktorRequest, retrofitRequest) = callBoth()

            assertThat(ktorRequest.header("Authorization")).isNull()
            assertThat(retrofitRequest.header("Authorization")).isNull()
        }

    @Test
    fun givenRequestWithAuthHeader_whenToken_thenExistingHeaderKept() =
        runTest {
            store.insertAuthToken("token-123")

            val (ktorRequest, retrofitRequest) = callBoth(auth = "other")

            assertThat(ktorRequest.header("Authorization")).isEqualTo("other")
            assertThat(retrofitRequest.header("Authorization")).isEqualTo("other")
            assertThat(ktorRequest.headers.entries.filter { it.key.equals("Authorization", true) }.flatMap { it.value }).hasSize(1)
            assertThat(retrofitRequest.headers.entries.filter { it.key.equals("Authorization", true) }.flatMap { it.value }).hasSize(1)
        }
}
