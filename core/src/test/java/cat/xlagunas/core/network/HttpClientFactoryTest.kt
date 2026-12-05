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
import com.google.gson.Gson
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.ServerResponseException
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import okhttp3.Interceptor
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import retrofit2.http.GET
import org.assertj.core.api.Assertions.assertThat as assertJThat

class HttpClientFactoryTest {
    private val server = MockWebServer()

    @get:Rule
    val backend = FakeBackend()

    private var client: HttpClient? = null

    @Before
    fun setUp() {
        server.start()
    }

    @After
    fun tearDown() {
        client?.close()
        server.shutdown()
    }

    private fun ktor(baseUrl: String = backend.url): HttpClient =
        HttpClientFactory.ktorClient(OkHttp.create(), baseUrl).also { client = it }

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

    @Test
    fun givenJsonResponse_whenCallingThroughRetrofit_thenParsesWithGson() {
        server.enqueue(MockResponse().setBody("""{"value":"hi"}"""))

        val result = runBlocking { api().echoSuspend() }

        assertJThat(result).isEqualTo(EchoDto("hi"))
    }

    @Test
    fun givenInterceptors_whenRequest_thenAppliedInOrder() {
        server.enqueue(MockResponse().setBody("""{"value":"hi"}"""))
        val first = headerInterceptor("1")
        val second = headerInterceptor("2")

        runBlocking { api(listOf(first, second)).echoSuspend() }

        assertJThat(server.takeRequest().headers.values("X-Order")).containsExactly("1", "2")
    }

    private fun api(interceptors: List<Interceptor> = emptyList()): EchoApi =
        HttpClientFactory
            .retrofit(server.url("/").toString(), HttpClientFactory.okHttpClient(interceptors), Gson())
            .create(EchoApi::class.java)

    private fun headerInterceptor(value: String) =
        Interceptor { chain ->
            chain.proceed(chain.request().newBuilder().addHeader("X-Order", value).build())
        }

    interface EchoApi {
        @GET("/echo/")
        suspend fun echoSuspend(): EchoDto
    }

    data class EchoDto(val value: String)

    @Serializable
    data class Echo(val value: String, val missing: String? = null)

    @Serializable
    data class Body(val name: String, val nickname: String?)
}
