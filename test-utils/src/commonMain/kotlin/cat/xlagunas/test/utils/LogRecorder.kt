package cat.xlagunas.test.utils

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import kotlin.time.Duration

/**
 * Records Kermit logs during a test so tests can await expected (error) logs.
 * Kermit's writers are replaced for the test and restored afterwards.
 */
class LogRecorder : TestLifecycle() {
    data class LogEntry(
        val severity: Severity,
        val message: String,
        val throwable: Throwable?,
    )

    val entries = StateRecorder<LogEntry>()

    private val writer =
        object : LogWriter() {
            override fun log(
                severity: Severity,
                message: String,
                tag: String,
                throwable: Throwable?,
            ) {
                entries.record(LogEntry(severity, message, throwable))
            }
        }

    override fun wrap(test: () -> Unit) {
        val previous = Logger.config.logWriterList
        Logger.setLogWriters(writer)
        try {
            test()
        } finally {
            Logger.setLogWriters(previous)
        }
    }

    fun awaitError(timeout: Duration = StateRecorder.DEFAULT_TIMEOUT): LogEntry =
        entries.awaitValue(
            timeout,
        ) { it.severity >= Severity.Warn }

    fun awaitMessage(
        text: String,
        timeout: Duration = StateRecorder.DEFAULT_TIMEOUT,
    ): LogEntry = entries.awaitValue(timeout) { it.message.contains(text) }
}
