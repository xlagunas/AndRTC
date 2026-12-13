package cat.xlagunas.user.auth

import assertk.assertThat
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.test.utils.InMemoryKeyValueStore
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.http.ReceivedRequest
import cat.xlagunas.test.utils.http.ok
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test

class AuthHeaderPluginTest {
    @get:Rule
    val backend = FakeBackend()

    private val store = AuthPreferenceDataStore(InMemoryKeyValueStore())
    private var ktor: HttpClient? = null

    @After
    fun tearDown() {
        ktor?.close()
    }

    private fun ktorClient(): HttpClient =
        HttpClientFactory.ktorClient(backend.engine, backend.url) {
            install(AuthHeaderPlugin(store))
        }.also { ktor = it }

    private suspend fun ping(auth: String? = null): ReceivedRequest {
        backend.respondTo("GET", "/ping", ok())
        ktorClient().get("ping") { auth?.let { header("Authorization", it) } }
        return backend.awaitRequest()
    }

    @Test
    fun givenToken_whenRequest_thenSendsTokenAsAuthorizationHeader() =
        runTest {
            store.insertAuthToken("token-123")

            val request = ping()

            assertThat(request.header("Authorization")).isEqualTo("token-123")
        }

    @Test
    fun givenNoToken_whenRequest_thenNoAuthHeader() =
        runTest {
            val request = ping()

            assertThat(request.header("Authorization")).isNull()
        }

    @Test
    fun givenRequestWithAuthHeader_whenToken_thenExistingHeaderKept() =
        runTest {
            store.insertAuthToken("token-123")

            val request = ping(auth = "other")

            assertThat(request.header("Authorization")).isEqualTo("other")
            assertThat(request.headers.entries.filter { it.key.equals("Authorization", true) }.flatMap { it.value }).hasSize(1)
        }
}
