package cat.xlagunas.test.utils

import kotlin.time.Duration
import kotlin.time.TimeSource

/** A lock whose holder can wait, blocking its thread, for another thread to signal a change. */
internal interface Monitor {
    fun lock()

    fun unlock()

    /** Wakes every waiting thread. Call it holding the lock. */
    fun signalAll()

    /**
     * Releases the lock until a signal or [timeout], then takes it again. May wake up early.
     * Call it holding the lock.
     */
    fun await(timeout: Duration)
}

internal expect fun createMonitor(): Monitor

internal inline fun <R> Monitor.withLock(block: () -> R): R {
    lock()
    try {
        return block()
    } finally {
        unlock()
    }
}

/** Waits until [result] is not null or [timeout] ends, and returns its last value. Call it holding the lock. */
internal inline fun <R : Any> Monitor.awaitNotNull(
    timeout: Duration,
    result: () -> R?,
): R? {
    val deadline = TimeSource.Monotonic.markNow() + timeout
    var found = result()
    while (found == null) {
        val remaining = -deadline.elapsedNow()
        if (!remaining.isPositive()) break
        await(remaining)
        found = result()
    }
    return found
}
