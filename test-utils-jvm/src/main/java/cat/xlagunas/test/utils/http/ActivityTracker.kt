package cat.xlagunas.test.utils.http

import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.time.Duration

/**
 * Counts the work in flight in a [FakeBackend]: engine tasks queued or running plus handlers
 * still open (e.g. waiting on a [ResponseGate]). [awaitIdle] waits for the count to reach zero.
 */
internal class ActivityTracker {
    private val lock = ReentrantLock()
    private val idle = lock.newCondition()
    private var busy = 0

    fun begin() {
        lock.withLock { busy++ }
    }

    fun end() {
        lock.withLock {
            busy--
            if (busy == 0) idle.signalAll()
        }
    }

    fun awaitIdle(timeout: Duration) {
        lock.withLock {
            var remaining = timeout.inWholeNanoseconds
            while (busy > 0 && remaining > 0) {
                remaining = idle.awaitNanos(remaining)
            }
            if (busy > 0) throw AssertionError("FakeBackend still busy ($busy) after $timeout")
        }
    }
}
