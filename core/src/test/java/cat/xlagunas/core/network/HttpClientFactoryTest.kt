package cat.xlagunas.core.network

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import assertk.assertions.startsWith
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.http.FakeResponse
import cat.xlagunas.test.utils.http.httpError
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.ServerResponseException
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import org.junit.Rule
import kotlin.test.AfterTest
import kotlin.test.Test

class HttpClientFactoryTest {
    @get:Rule
    val backend = FakeBackend()

    private var client: HttpClient? = null

    @AfterTest
    fun tearDown() {
        client?.close()
    }

    private fun ktor(baseUrl: String = backend.url): HttpClient = HttpClientFactory.ktorClient(backend.engine, baseUrl).also { client = it }

    private fun json(body: String) = FakeResponse(body = body, json = true)

    @Test
    fun givenBaseUrlWithPathPrefix_whenRelativeGet_thenPathIsAppended() =
        runTest {
            backend.respondTo("GET", "/api/echo", json("""{"value":"hi"}"""))

            ktor("${backend.url}/api").get("echo")

            assertThat(backend.awaitRequest().path).isEqualTo("/api/echo")
        }

    @Test
    fun givenLeadingSlashPath_whenGet_thenHitsHostRoot() =
        runTest {
            backend.respondTo("GET", "/echo", json("""{"value":"hi"}"""))

            ktor("${backend.url}/api/").get("/echo")

            assertThat(backend.awaitRequest().path).isEqualTo("/echo")
        }

    @Test
    fun givenUnknownKeys_whenDecoding_thenIgnored() =
        runTest {
            backend.respondTo("GET", "/echo", json("""{"value":"hi","extra":1}"""))

            val echo = ktor().get("echo").body<Echo>()

            assertThat(echo).isEqualTo(Echo("hi", null))
        }

    @Test
    fun givenMissingNullableField_whenDecoding_thenNull() =
        runTest {
            backend.respondTo("GET", "/echo", json("""{"value":"hi"}"""))

            val echo = ktor().get("echo").body<Echo>()

            assertThat(echo.missing).isNull()
        }

    @Test
    fun givenNullField_whenPosting_thenFieldOmitted() =
        runTest {
            backend.respondTo("POST", "/people", FakeResponse())

            ktor().post("people") {
                contentType(ContentType.Application.Json)
                setBody(Body("a", null))
            }

            val request = backend.awaitRequest()
            assertThat(request.body).isEqualTo("""{"name":"a"}""")
            assertThat(request.header("Content-Type")!!).startsWith("application/json")
        }

    @Test
    fun givenClientError_whenGet_thenThrowsClientRequestException() =
        runTest {
            backend.respondTo("GET", "/echo", httpError(404, ""))

            assertFailure { ktor().get("echo") }.isInstanceOf<ClientRequestException>()
        }

    @Test
    fun givenServerError_whenGet_thenThrowsServerResponseException() =
        runTest {
            backend.respondTo("GET", "/echo", httpError(500, ""))

            assertFailure { ktor().get("echo") }.isInstanceOf<ServerResponseException>()
        }

    @Serializable
    data class Echo(val value: String, val missing: String?)

    @Serializable
    data class Body(val name: String, val nickname: String?)
}
