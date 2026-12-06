package cat.xlagunas.test.utils.http

import cat.xlagunas.test.utils.StateRecorder
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Fake HTTP backend for tests, whose responses are chosen by method and path, never by
 * request order. A request with no matching route gets a 404 and fails the test once its
 * body has run.
 *
 * Tests only see [FakeResponse], [ReceivedRequest], [engine] and [url]; the engine is a Ktor
 * `MockEngine`, so no socket is opened.
 *
 * The backend owns the engine's dispatcher and counts its queued and running tasks plus the
 * handlers still open. Ktor resumes a caller running on an unconfined dispatcher on the engine
 * thread that completes the call, so the client-side work after a response (repository,
 * ViewModel) runs inside a counted task and [awaitIdle] waits for it too.
 */
class FakeBackend(private val gateTimeout: Duration = DEFAULT_TIMEOUT) : TestRule {
    private val routes = RouteTable()
    private val received = StateRecorder<ReceivedRequest>()
    private val awaited = AtomicInteger(0)
    private val unmatched = CopyOnWriteArrayList<String>()
    private val tracker = ActivityTracker()
    private val engineDispatcher = TrackingDispatcher(tracker)
    private val engines = CopyOnWriteArrayList<HttpClientEngine>()

    /** Base URL of the backend, without a trailing slash. Constant; safe to read at any time. */
    val url: String = "http://fake.backend"

    /**
     * An engine answering from this backend. Each read returns a new `MockEngine` sharing this
     * backend's routes and dispatcher (a client may close its engine), so give each client its
     * own read. Safe to read before the rule runs; every engine is closed when the rule ends.
     */
    val engine: HttpClientEngine
        get() =
            MockEngine.create {
                dispatcher = engineDispatcher
                addHandler { request -> handle(request) }
            }.also { engines.add(it) }

    /** Every request received so far, in arrival order. Not affected by [awaitRequest]. */
    val requests: List<ReceivedRequest>
        get() = received.values

    /**
     * Answers [method] requests whose path (without query) fully matches the [path] regex.
     * [path] is a raw regex, so escape literal `.` or `+`. The latest registration for the
     * same method and path wins.
     */
    fun respondTo(
        method: String,
        path: String,
        response: FakeResponse,
    ) = routes.respondTo(method, path, response)

    /**
     * Returns the next request not yet returned by this method, in arrival order, failing if
     * none arrives within [timeout].
     */
    fun awaitRequest(timeout: Duration = DEFAULT_TIMEOUT): ReceivedRequest {
        val index = awaited.getAndIncrement()
        return received.awaitCount(index + 1, timeout)[index]
    }

    /**
     * Returns when no engine task is queued or running and no handler is open, i.e. every
     * request has been answered and the client work it resumed has finished. Fails after
     * [timeout].
     */
    fun awaitIdle(timeout: Duration = DEFAULT_TIMEOUT) = tracker.awaitIdle(timeout)

    override fun apply(
        base: Statement,
        description: Description,
    ): Statement =
        object : Statement() {
            override fun evaluate() {
                val failure =
                    try {
                        base.evaluate()
                        null
                    } catch (t: Throwable) {
                        t
                    } finally {
                        engines.forEach { it.close() }
                        engineDispatcher.shutdown()
                    }
                val unmatchedReport =
                    unmatched.takeIf { it.isNotEmpty() }
                        ?.let { AssertionError("Requests with no fake response: ${it.joinToString()}") }
                when {
                    failure != null -> throw failure.apply { unmatchedReport?.let(::addSuppressed) }
                    unmatchedReport != null -> throw unmatchedReport
                }
            }
        }

    private suspend fun MockRequestHandleScope.handle(request: HttpRequestData): HttpResponseData {
        tracker.begin()
        try {
            val receivedRequest = request.toReceivedRequest()
            received.record(receivedRequest)
            val method = receivedRequest.method
            val path = receivedRequest.path
            val response = routes.match(method, path)
            if (response == null) {
                unmatched.add("$method $path")
                return respond("No fake response for $method $path", HttpStatusCode.NotFound)
            }
            val gate = response.gate
            if (gate != null && !gate.await(gateTimeout)) {
                unmatched.add("$method $path (gate never released)")
                return respond("Gate never released for $method $path", HttpStatusCode.InternalServerError)
            }
            if (response.disconnect) throw IOException("FakeBackend dropped the connection for $method $path")
            val headers = if (response.json) headersOf(HttpHeaders.ContentType, "application/json") else headersOf()
            return respond(response.body, HttpStatusCode.fromValue(response.code), headers)
        } finally {
            tracker.end()
        }
    }

    private suspend fun HttpRequestData.toReceivedRequest(): ReceivedRequest {
        // Content-Type lives on the body, not in HttpRequestData.headers.
        val contentType = body.contentType?.let { mapOf(HttpHeaders.ContentType to listOf(it.toString())) }.orEmpty()
        return ReceivedRequest(
            method = method.value,
            path = url.encodedPath,
            query = url.encodedQuery.ifEmpty { null },
            headers = headers.entries().associate { it.key to it.value } + contentType,
            body = body.toByteArray().decodeToString(),
        )
    }

    /** Runs engine work on daemon threads and counts every task in [tracker] until it finishes. */
    private class TrackingDispatcher(
        private val tracker: ActivityTracker,
    ) : CoroutineDispatcher() {
        private val executor: ExecutorService =
            Executors.newCachedThreadPool { runnable -> Thread(runnable, "FakeBackend-engine").apply { isDaemon = true } }

        override fun dispatch(
            context: CoroutineContext,
            block: Runnable,
        ) {
            tracker.begin()
            try {
                executor.execute {
                    try {
                        block.run()
                    } finally {
                        tracker.end()
                    }
                }
            } catch (e: RejectedExecutionException) {
                // The rule has ended: let late work finish elsewhere instead of losing it.
                tracker.end()
                Dispatchers.IO.dispatch(context, block)
            }
        }

        fun shutdown() = executor.shutdown()
    }

    companion object {
        val DEFAULT_TIMEOUT = 5.seconds
    }
}
