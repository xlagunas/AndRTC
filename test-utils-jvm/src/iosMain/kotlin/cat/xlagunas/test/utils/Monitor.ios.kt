package cat.xlagunas.test.utils

import platform.Foundation.NSCondition
import platform.Foundation.NSDate
import platform.Foundation.dateWithTimeIntervalSinceNow
import kotlin.time.Duration
import kotlin.time.DurationUnit

internal actual fun createMonitor(): Monitor =
    object : Monitor {
        private val condition = NSCondition()

        override fun lock() = condition.lock()

        override fun unlock() = condition.unlock()

        override fun signalAll() = condition.broadcast()

        override fun await(timeout: Duration) {
            condition.waitUntilDate(NSDate.dateWithTimeIntervalSinceNow(timeout.toDouble(DurationUnit.SECONDS)))
        }
    }
