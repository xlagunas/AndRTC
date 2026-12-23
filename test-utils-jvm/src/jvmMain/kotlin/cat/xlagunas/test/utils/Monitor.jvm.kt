package cat.xlagunas.test.utils

import java.util.concurrent.locks.ReentrantLock
import kotlin.time.Duration

internal actual fun createMonitor(): Monitor =
    object : Monitor {
        private val lock = ReentrantLock()
        private val changed = lock.newCondition()

        override fun lock() = lock.lock()

        override fun unlock() = lock.unlock()

        override fun signalAll() = changed.signalAll()

        override fun await(timeout: Duration) {
            changed.awaitNanos(timeout.inWholeNanoseconds)
        }
    }
