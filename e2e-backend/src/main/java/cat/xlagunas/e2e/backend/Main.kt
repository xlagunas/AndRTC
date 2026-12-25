package cat.xlagunas.e2e.backend

import java.net.BindException
import java.util.concurrent.CountDownLatch
import kotlin.system.exitProcess

private const val DEFAULT_PORT = 8484

fun main() {
    val port = System.getenv("E2E_BACKEND_PORT")?.toIntOrNull() ?: DEFAULT_PORT
    // Only to measure the app on a real phone, on a network you trust: the address of this computer.
    val host = System.getenv("E2E_BACKEND_HOST") ?: "127.0.0.1"
    val backend = E2eBackend(host)
    try {
        backend.start(port)
    } catch (e: Throwable) {
        if (generateSequence(e) { it.cause }.none { it is BindException }) throw e
        System.err.println("Port $port is in use")
        exitProcess(1)
    }
    println("e2e-backend listening on ${backend.url}")
    CountDownLatch(1).await()
}
