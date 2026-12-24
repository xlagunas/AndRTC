package cat.xlagunas.test.utils.http

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.any
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import assertk.assertions.messageContains
import assertk.assertions.startsWith
import cat.xlagunas.test.utils.StateRecorder
import cat.xlagunas.test.utils.SynchronizedList
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

class FakeBackendTest {
    private val backend = FakeBackend()

    private val clients = SynchronizedList<HttpClient>()

    /** Common tests have no JUnit rules: runs [body] as the rule would and closes the clients. */
    private fun backendTest(body: suspend () -> Unit) =
        backend.wrap {
            try {
                runBlocking { body() }
            } finally {
                clients.toList().forEach { it.close() }
            }
        }

    private fun client(target: FakeBackend = backend): HttpClient =
        HttpClient(
            target.engine,
        ) { expectSuccess = false }.also { clients.add(it) }

    private fun get(
        target: FakeBackend,
        path: String,
    ): HttpResponse = runBlocking { client(target).get(target.url + path) }

    private fun HttpResponse.text(): String = runBlocking { bodyAsText() }

    @Test
    fun givenStubbedRoute_whenRequested_thenReturnsFixture() =
        backendTest {
            backend.respondTo("GET", "/selftest/", ok("selftest/hello.json"))

            val response = get(backend, "/selftest/")

            assertThat(response.status.value).isEqualTo(200)
            assertThat(response.text().trim()).isEqualTo("""{"value":"hello"}""")
            assertThat(response.headers[HttpHeaders.ContentType]).isNotNull().startsWith("application/json")
        }

    @Test
    fun givenRegexRoute_whenRequestedWithId_thenMatches() =
        backendTest {
            backend.respondTo("POST", "/contact/\\d+/accept", ok())

            val response = client().post(backend.url + "/contact/42/accept")

            assertThat(response.status.value).isEqualTo(200)
        }

    @Test
    fun givenQueryString_whenRequested_thenMatchesPathOnly() =
        backendTest {
            backend.respondTo("GET", "/contact/search/anna", ok())

            assertThat(get(backend, "/contact/search/anna?x=1").status.value).isEqualTo(200)
        }

    @Test
    fun givenTwoRegistrations_whenRequested_thenLatestWins() =
        backendTest {
            backend.respondTo("GET", "/user/", httpError(500))
            backend.respondTo("GET", "/user/", ok())

            val response = get(backend, "/user/")

            assertThat(response.status.value).isEqualTo(200)
            assertThat(response.text()).isEqualTo("")
        }

    @Test
    fun givenHttpError_whenRequested_thenStatusAndBody() =
        backendTest {
            backend.respondTo("GET", "/user/", httpError(503, "down"))

            val response = get(backend, "/user/")

            assertThat(response.status.value).isEqualTo(503)
            assertThat(response.text()).isEqualTo("down")
            assertThat(response.headers[HttpHeaders.ContentType]).isNull()
        }

    @Test
    fun givenUnstubbedRequest_whenRequested_thenNotFoundAndRuleFails() =
        backendTest {
            val other = FakeBackend()
            var code = 0
            var body = ""
            val test = {
                val response = get(other, "/nope/")
                code = response.status.value
                body = response.text()
            }

            assertFailure { other.wrap(test) }
                .isInstanceOf<AssertionError>()
                .messageContains("GET /nope/")
            assertThat(code).isEqualTo(404)
            assertThat(body).isEqualTo("No fake response for GET /nope/")
        }

    @Test
    fun givenUnstubbedRequestAndFailingBody_whenRuleFinishes_thenUnmatchedReportedAsSuppressed() =
        backendTest {
            val other = FakeBackend()
            val test = {
                get(other, "/nope/")
                throw IllegalStateException("body failed")
            }

            val thrown = runCatching { other.wrap(test) }.exceptionOrNull()

            assertThat(thrown).isNotNull().isInstanceOf<IllegalStateException>().messageContains("body failed")
            assertThat(thrown!!.suppressedExceptions.map { it.message.orEmpty() }).any { it.contains("GET /nope/") }
        }

    @Test
    fun givenEngineReadBeforeRuleRuns_whenTestRuns_thenBackendAnswers() =
        backendTest {
            val holder =
                object {
                    val other = FakeBackend()
                    val engine = other.engine
                }
            var code = 0
            val test = {
                holder.other.respondTo("GET", "/user/", ok())
                val client = HttpClient(holder.engine) { expectSuccess = false }
                code = runBlocking { client.get(holder.other.url + "/user/").status.value }
                client.close()
            }

            holder.other.wrap(test)

            assertThat(code).isEqualTo(200)
        }

    @Test
    fun givenTwoClientsOnBackend_whenFirstClosed_thenSecondStillServed() =
        backendTest {
            backend.respondTo("GET", "/user/", ok())
            val first = client()
            val second = client()
            assertThat(first.get(backend.url + "/user/").status.value).isEqualTo(200)

            first.close()

            assertThat(second.get(backend.url + "/user/").status.value).isEqualTo(200)
        }

    @Test
    fun givenRequestMade_whenAwaitRequest_thenReturnsIt() =
        backendTest {
            backend.respondTo("GET", "/user/", ok())

            get(backend, "/user/")

            val recorded: ReceivedRequest = backend.awaitRequest()
            assertThat(recorded.method).isEqualTo("GET")
            assertThat(recorded.path).isEqualTo("/user/")
            assertThat(backend.requests).containsExactly(recorded)
        }

    @Test
    fun givenTwoRequests_whenAwaitingTwice_thenReturnedInOrderAndRequestsKeepsBoth() =
        backendTest {
            backend.respondTo("GET", "/user/", ok())
            backend.respondTo("GET", "/contact/list", ok())

            get(backend, "/user/")
            get(backend, "/contact/list")

            assertThat(backend.awaitRequest().path).isEqualTo("/user/")
            assertThat(backend.awaitRequest().path).isEqualTo("/contact/list")
            assertThat(backend.requests.map { it.path }).containsExactly("/user/", "/contact/list")
        }

    @Test
    fun givenNoRequest_whenAwaitRequest_thenFailsAfterTimeout() =
        backendTest {
            assertFailure { backend.awaitRequest(100.milliseconds) }.isInstanceOf<AssertionError>()
        }

    @Test
    fun givenCannedResponses_thenDescribeThemselves() =
        backendTest {
            assertThat(ok()).isEqualTo(FakeResponse(code = 200, body = "", json = true))
            assertThat(httpError(401)).isEqualTo(FakeResponse(code = 401))
            assertThat(disconnect().disconnect).isTrue()
            assertThat(malformedJson().body).isEqualTo("{\"broken\"")
        }

    @Test
    fun givenMissingFixture_whenLoading_thenFailsWithPath() =
        backendTest {
            assertFailure { fixture("missing/file.json") }
                .isInstanceOf<IllegalArgumentException>()
                .messageContains("Fixture not found: missing/file.json")
        }

    @Test
    fun givenPostWithHeadersAndQuery_whenReceived_thenExposedWithoutEngineTypes() =
        backendTest {
            backend.respondTo("POST", "/contact/search/.*", ok())

            client().post("${backend.url}/contact/search/jo%20rdi%2Fx?page=2") {
                header("Authorization", "token-1")
                contentType(ContentType.Application.Json)
                setBody("""{"a":1}""")
            }

            val recorded = backend.awaitRequest()
            assertThat(recorded.method).isEqualTo("POST")
            assertThat(recorded.path).isEqualTo("/contact/search/jo%20rdi%2Fx")
            assertThat(recorded.query).isEqualTo("page=2")
            assertThat(recorded.header("authorization")).isEqualTo("token-1")
            assertThat(recorded.header("Content-Type")).isNotNull().startsWith("application/json")
            assertThat(recorded.body).isEqualTo("""{"a":1}""")
        }

    @Test
    fun givenGetWithoutQuery_whenReceived_thenQueryIsNull() =
        backendTest {
            backend.respondTo("GET", "/user/", ok())

            get(backend, "/user/")

            val recorded = backend.awaitRequest()
            assertThat(recorded.query).isNull()
            assertThat(recorded.body).isEqualTo("")
        }

    @Test
    fun givenDisconnect_whenRequested_thenIOExceptionAndOneRequest() =
        backendTest {
            backend.respondTo("GET", "/user/", disconnect())

            assertFailure { runBlocking { client().get(backend.url + "/user/") } }.isInstanceOf<IOException>()
            assertThat(backend.requests).hasSize(1)
        }

    @Test
    fun givenMalformedJson_whenRequested_thenBodyIsNotValidJson() =
        backendTest {
            backend.respondTo("GET", "/user/", malformedJson())

            val response = get(backend, "/user/")
            val body = response.text()

            assertThat(response.status.value).isEqualTo(200)
            assertThat(response.headers[HttpHeaders.ContentType]).isNotNull().startsWith("application/json")
            assertFailure { Json.parseToJsonElement(body) }.isInstanceOf<IllegalArgumentException>()
        }

    @Test
    fun givenHeldResponse_whenRequestSent_thenRequestRecordedBeforeRelease() =
        backendTest {
            val gate = ResponseGate()
            backend.respondTo("GET", "/selftest/", ok("selftest/hello.json").heldBy(gate))

            val call =
                CoroutineScope(Dispatchers.Default).async {
                    val response = client().get(backend.url + "/selftest/")
                    response.status.value to response.bodyAsText().trim()
                }
            val recorded = backend.awaitRequest()

            assertThat(recorded.path).isEqualTo("/selftest/")
            // Bounded wait: a held response must not reach the client before release.
            assertThat(withTimeoutOrNull(300.milliseconds) { call.await() }).isNull()
            gate.release()
            assertThat(withTimeout(5.seconds) { call.await() }).isEqualTo(200 to """{"value":"hello"}""")
        }

    @Test
    fun givenRequestReceived_whenRouteChanges_thenItKeepsTheFirstResponse() =
        backendTest {
            val client = client()
            // Repeated: the change has to land while the request is being handled.
            repeat(2_000) {
                backend.respondTo("GET", "/changing", ok())
                coroutineScope {
                    val response = async(Dispatchers.Default) { client.get(backend.url + "/changing") }
                    backend.awaitRequest()
                    backend.respondTo("GET", "/changing", httpError(500))

                    assertThat(response.await().status.value).isEqualTo(200)
                }
            }
        }

    @Test
    fun givenGateNeverReleased_whenRequestSent_thenServerErrorAndRuleFails() =
        backendTest {
            val other = FakeBackend(gateTimeout = 100.milliseconds)
            var code = 0
            val test = {
                other.respondTo("GET", "/selftest/", ok().heldBy(ResponseGate()))
                code = get(other, "/selftest/").status.value
            }

            val thrown = runCatching { other.wrap(test) }.exceptionOrNull()

            assertThat(code).isEqualTo(500)
            assertThat(thrown).isNotNull().isInstanceOf<AssertionError>()
            assertThat(thrown!!).messageContains("GET /selftest/ (gate never released)")
        }

    @Test
    fun givenHeldResponseInRunTest_whenVirtualTimeAdvances_thenGateStillHeld() =
        backend.wrap {
            runTest {
                val gate = ResponseGate()
                backend.respondTo("GET", "/selftest/", ok("selftest/hello.json").heldBy(gate))
                val call = async(Dispatchers.Default) { client().get("${backend.url}/selftest/") }
                backend.awaitRequest()

                delay(10.seconds) // virtual, skipped instantly; must not fire the 5 s gate timeout

                gate.release()
                assertThat(call.await().status.value).isEqualTo(200)
            }
        }

    @Test
    fun givenReleasedGate_whenAwaitIdle_thenClientWorkAfterResponseIsDone() =
        backendTest {
            val gate = ResponseGate()
            backend.respondTo("GET", "/selftest/", ok("selftest/hello.json").heldBy(gate))
            val afterResponse = StateRecorder<Unit>()
            val client = client()

            CoroutineScope(Dispatchers.Unconfined).launch {
                client.get("${backend.url}/selftest/")
                afterResponse.record(Unit)
            }
            backend.awaitRequest()
            assertThat(afterResponse.values).hasSize(0)
            gate.release()
            backend.awaitIdle()

            assertThat(afterResponse.values).hasSize(1)
        }

    @Test
    fun givenHeldRequest_whenAwaitIdle_thenFailsAfterTimeout() =
        backendTest {
            val gate = ResponseGate()
            backend.respondTo("GET", "/selftest/", ok().heldBy(gate))
            val call = CoroutineScope(Dispatchers.Default).async { client().get("${backend.url}/selftest/").status.value }
            backend.awaitRequest()

            assertFailure { backend.awaitIdle(200.milliseconds) }
                .isInstanceOf<AssertionError>()
                .messageContains("FakeBackend still busy")

            gate.release()
            assertThat(withTimeout(5.seconds) { call.await() }).isEqualTo(200)
        }

    @Test
    fun givenNoRequests_whenAwaitIdle_thenReturnsImmediately() =
        backendTest {
            val elapsed = measureTime { backend.awaitIdle() }

            assertThat(elapsed < 1.seconds).isTrue()
        }
}
