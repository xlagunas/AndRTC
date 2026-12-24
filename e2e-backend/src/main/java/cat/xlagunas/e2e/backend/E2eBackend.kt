package cat.xlagunas.e2e.backend

import cat.xlagunas.test.utils.http.ReceivedRequest
import cat.xlagunas.test.utils.http.RouteTable
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.call
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration.Companion.milliseconds

/**
 * Fake HTTP backend for E2E flows. Routes are selected by scenario through
 * `POST /__scenario/{name}`, which also resets the request log; `GET /__requests` returns the
 * non-control requests received since then and `GET /__health` answers `ok`.
 * `GET /picture/{id}.png` is a contact picture in every scenario.
 *
 * It listens on [host], this computer only by default; [scenarios] are given its base URL.
 */
class E2eBackend(
    private val host: String = "127.0.0.1",
    scenarios: (baseUrl: () -> String) -> Map<String, (RouteTable) -> Unit> = Scenarios::all,
) {
    private val scenarios = scenarios { url }
    private var server: EmbeddedServer<*, *>? = null
    private var port: Int = 0
    private val routes = RouteTable()
    private val log = CopyOnWriteArrayList<ReceivedRequest>()

    /** Base URL without a trailing slash; valid after [start]. */
    val url: String
        get() = "http://$host:$port"

    /** Starts listening on [port] (0 picks a free one); throws when the port is taken. */
    fun start(port: Int) {
        val started =
            embeddedServer(CIO, port = port, host = host) {
                intercept(ApplicationCallPipeline.Call) { dispatch(call) }
            }
        started.start(wait = false)
        try {
            this.port = runBlocking { started.engine.resolvedConnectors().first().port }
        } catch (e: Throwable) {
            started.stop(gracePeriodMillis = 0, timeoutMillis = 1_000)
            throw e
        }
        server = started
    }

    fun shutdown() {
        server?.stop(gracePeriodMillis = 0, timeoutMillis = 1_000)
        server = null
    }

    private suspend fun select(
        call: ApplicationCall,
        name: String,
    ) {
        val scenario = scenarios[name]
        if (scenario == null) {
            call.respondText(
                "Unknown scenario '$name'. Known: ${scenarios.keys.sorted().joinToString()}",
                status = HttpStatusCode.NotFound,
            )
            return
        }
        synchronized(this) {
            routes.clear()
            log.clear()
            scenario(routes)
        }
        call.respondText("ok")
    }

    private suspend fun respondRequestLog(call: ApplicationCall) {
        val body =
            buildJsonArray {
                log.forEach {
                    addJsonObject {
                        put("method", it.method)
                        put("path", it.path)
                        put("query", it.query)
                        put("body", it.body)
                    }
                }
            }.toString()
        call.respondText(body, ContentType.Application.Json)
    }

    private suspend fun dispatch(call: ApplicationCall) {
        val received = call.toReceivedRequest()
        val path = received.path
        when {
            path == "/__health" -> call.respondText("ok")
            path == "/__requests" -> respondRequestLog(call)
            path.startsWith("/__scenario/") && received.method == "POST" -> select(call, path.removePrefix("/__scenario/"))
            received.method == "GET" && PICTURE.matches(path) -> {
                delay(PICTURE_DELAY)
                val id = PICTURE.matchEntire(path)!!.groupValues[1].toInt()
                call.respondBytes(contactPicture(id), ContentType.Image.PNG)
            }
            else -> {
                log.add(received)
                val response = routes.match(received.method, path)
                if (response != null) {
                    call.respondFake(response)
                } else {
                    call.respondText("No route for ${received.method} $path", status = HttpStatusCode.NotFound)
                }
            }
        }
    }

    private companion object {
        val PICTURE = Regex("/picture/(\\d{1,6})\\.png")

        // Like a real network, so pictures arrive while the list scrolls.
        val PICTURE_DELAY = 200.milliseconds
    }
}
