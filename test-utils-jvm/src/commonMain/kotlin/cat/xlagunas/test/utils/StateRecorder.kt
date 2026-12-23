package cat.xlagunas.test.utils

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Thread-safe list of emitted values that tests can wait on.
 *
 * Values may be recorded from any thread (engine threads, coroutines). Waits are bounded and
 * fail with the values recorded so far. [close] runs [onClose] at most once, e.g. to stop the
 * source the recorder listens to.
 */
class StateRecorder<T>(
    private val onClose: () -> Unit = {},
) : AutoCloseable {
    private val monitor = createMonitor()
    private var closed = false
    private val recorded = mutableListOf<T>()

    val values: List<T>
        get() = monitor.withLock { recorded.toList() }

    fun record(value: T) {
        monitor.withLock {
            recorded.add(value)
            monitor.signalAll()
        }
    }

    fun awaitCount(
        count: Int,
        timeout: Duration = DEFAULT_TIMEOUT,
    ): List<T> =
        awaitUntil(timeout, { "Expected at least $count values within $timeout but got $it" }) {
            if (recorded.size >= count) Found(recorded.take(count)) else null
        }

    fun awaitValue(
        timeout: Duration = DEFAULT_TIMEOUT,
        predicate: (T) -> Boolean,
    ): T =
        awaitUntil(timeout, { "No value matched within $timeout; got $it" }) {
            recorded.indexOfFirst(predicate).takeIf { it >= 0 }?.let { Found(recorded[it]) }
        }

    override fun close() {
        val firstClose = monitor.withLock { !closed.also { closed = true } }
        if (firstClose) onClose()
    }

    private class Found<R>(
        val value: R,
    )

    private fun <R> awaitUntil(
        timeout: Duration,
        failure: (List<T>) -> String,
        result: () -> Found<R>?,
    ): R =
        monitor.withLock {
            val found = monitor.awaitNotNull(timeout, result)
            (found ?: throw AssertionError(failure(recorded.toList()))).value
        }

    companion object {
        val DEFAULT_TIMEOUT = 5.seconds
    }
}
