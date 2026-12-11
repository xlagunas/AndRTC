package cat.xlagunas.conference.ui

import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlin.time.Clock
import kotlin.time.Instant

/** A [Clock] on the virtual time of [scheduler], so tests move time with the coroutine scheduler. */
class TestClock(private val scheduler: TestCoroutineScheduler) : Clock {
    override fun now(): Instant = Instant.fromEpochMilliseconds(scheduler.currentTime)
}
