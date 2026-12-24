package cat.xlagunas.test.utils

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotEqualTo
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import kotlin.test.Test
import kotlin.time.Duration.Companion.milliseconds

class LogRecorderTest {
    private val logs = LogRecorder()

    @Test
    fun givenNoLog_whenAwaitMessage_thenFailsWithinTimeout() =
        logs.wrap {
            assertFailure { logs.awaitMessage("never logged", timeout = 50.milliseconds) }
                .isInstanceOf(AssertionError::class)
        }

    @Test
    fun givenKermitError_whenLogged_thenAwaitErrorReturnsIt() =
        logs.wrap {
            val cause = IllegalStateException("boom")

            Logger.withTag("T").e("something failed", cause)

            val entry = logs.awaitError()
            assertThat(entry.message).isEqualTo("something failed")
            assertThat(entry.throwable).isEqualTo(cause)
            assertThat(entry.severity).isEqualTo(Severity.Error)
        }

    @Test
    fun givenKermitDebug_whenAwaitMessage_thenFound() =
        logs.wrap {
            Logger.d("hello world")

            assertThat(logs.awaitMessage("world").message).isEqualTo("hello world")
        }

    @Test
    fun givenRule_whenTestEnds_thenPreviousWritersRestored() {
        val recorder = LogRecorder()
        val before = Logger.config.logWriterList
        val test = {
            assertThat(Logger.config.logWriterList).isNotEqualTo(before)
        }

        recorder.wrap(test)

        assertThat(Logger.config.logWriterList).isEqualTo(before)
    }
}
