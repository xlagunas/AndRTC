package cat.xlagunas.test.utils.http

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration

/**
 * Keeps a [FakeResponse] pending until the test calls [release]. Attach it with
 * [heldBy]; the request is recorded as soon as it arrives, so tests can observe the
 * in-flight state before releasing the answer.
 */
class ResponseGate {
    private val released = CompletableDeferred<Unit>()

    /** Lets the held response go out. Safe to call more than once. */
    fun release() {
        released.complete(Unit)
    }

    /**
     * Waits for [release], returning false after [timeout]. The timeout runs on
     * [Dispatchers.Default] so it is wall-clock time even inside `runTest`, whose virtual
     * time would otherwise fire it immediately.
     */
    internal suspend fun await(timeout: Duration): Boolean =
        withContext(Dispatchers.Default) { withTimeoutOrNull(timeout) { released.await() } != null }
}
