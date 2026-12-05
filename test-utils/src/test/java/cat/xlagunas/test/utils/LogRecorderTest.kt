package cat.xlagunas.test.utils

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotEqualTo
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.Description
import org.junit.runners.model.Statement
import timber.log.Timber
import kotlin.time.Duration.Companion.milliseconds

class LogRecorderTest {
    @get:Rule
    val logs = LogRecorder()

    @Test
    fun givenTimberError_whenLogged_thenAwaitErrorReturnsIt() {
        val cause = IllegalStateException("boom")

        Timber.e(cause, "something failed")

        val entry = logs.awaitError()
        assertThat(entry.message).isEqualTo("something failed")
        assertThat(entry.throwable).isEqualTo(cause)
    }

    @Test
    fun givenNoLog_whenAwaitMessage_thenFailsWithinTimeout() {
        assertFailure { logs.awaitMessage("never logged", timeout = 50.milliseconds) }
            .isInstanceOf(AssertionError::class)
    }

    @Test
    fun givenDebugAndError_whenAwaitMessage_thenFirstContainingTextReturned() {
        Timber.d("hello world")

        assertThat(logs.awaitMessage("world").message).isEqualTo("hello world")
    }

    @Test
    fun givenKermitError_whenLogged_thenAwaitErrorReturnsIt() {
        val cause = IllegalStateException("boom")

        Logger.withTag("T").e("something failed", cause)

        val entry = logs.awaitError()
        assertThat(entry.message).isEqualTo("something failed")
        assertThat(entry.throwable).isEqualTo(cause)
        assertThat(entry.severity).isEqualTo(Severity.Error)
    }

    @Test
    fun givenKermitDebug_whenAwaitMessage_thenFound() {
        Logger.d("hello world")

        assertThat(logs.awaitMessage("world").message).isEqualTo("hello world")
    }

    @Test
    fun givenRule_whenTestEnds_thenPreviousWritersRestored() {
        val recorder = LogRecorder()
        val before = Logger.config.logWriterList
        val statement =
            object : Statement() {
                override fun evaluate() {
                    assertThat(Logger.config.logWriterList).isNotEqualTo(before)
                }
            }

        recorder.apply(statement, Description.EMPTY).evaluate()

        assertThat(Logger.config.logWriterList).isEqualTo(before)
    }
}
