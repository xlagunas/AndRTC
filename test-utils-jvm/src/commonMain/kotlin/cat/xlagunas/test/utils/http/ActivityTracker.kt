package cat.xlagunas.test.utils.http

import cat.xlagunas.test.utils.awaitNotNull
import cat.xlagunas.test.utils.createMonitor
import cat.xlagunas.test.utils.withLock
import kotlin.time.Duration

/**
 * Counts the work in flight in a [FakeBackend]: engine tasks queued or running plus handlers
 * still open (e.g. waiting on a [ResponseGate]). [awaitIdle] waits for the count to reach zero.
 */
internal class ActivityTracker {
    private val monitor = createMonitor()
    private var busy = 0

    fun begin() {
        monitor.withLock { busy++ }
    }

    fun end() {
        monitor.withLock {
            busy--
            if (busy == 0) monitor.signalAll()
        }
    }

    fun awaitIdle(timeout: Duration) {
        monitor.withLock {
            monitor.awaitNotNull(timeout) { Unit.takeIf { busy == 0 } }
                ?: throw AssertionError("FakeBackend still busy ($busy) after $timeout")
        }
    }
}
