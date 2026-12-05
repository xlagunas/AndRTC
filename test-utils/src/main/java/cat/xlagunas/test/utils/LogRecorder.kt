package cat.xlagunas.test.utils

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import timber.log.Timber
import java.io.PrintWriter
import java.io.StringWriter
import kotlin.time.Duration

/**
 * Records Kermit and Timber logs during a test so tests can await expected (error) logs.
 * Kermit's writers are replaced for the test and restored afterwards.
 */
class LogRecorder : TestRule {
    data class LogEntry(
        val severity: Severity,
        val message: String,
        val throwable: Throwable?,
    )

    val entries = StateRecorder<LogEntry>()

    private val tree =
        object : Timber.Tree() {
            override fun log(
                priority: Int,
                tag: String?,
                message: String,
                t: Throwable?,
            ) {
                entries.record(LogEntry(priority.toSeverity(), message.withoutStackTrace(t), t))
            }
        }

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

    override fun apply(
        base: Statement,
        description: Description,
    ): Statement =
        object : Statement() {
            override fun evaluate() {
                val previous = Logger.config.logWriterList
                Logger.setLogWriters(writer)
                Timber.plant(tree)
                try {
                    base.evaluate()
                } finally {
                    Timber.uproot(tree)
                    Logger.setLogWriters(previous)
                }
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

    /** Timber appends the stack trace to the message when a throwable is logged; strip it. */
    private fun String.withoutStackTrace(t: Throwable?): String {
        if (t == null) return this
        val trace = StringWriter().also { t.printStackTrace(PrintWriter(it)) }.toString()
        return removeSuffix("\n$trace").removeSuffix("\n" + trace.trimEnd())
    }

    /** Android priorities (2 to 7) mapped by value, avoiding the android.jar stub in JVM tests. */
    private fun Int.toSeverity(): Severity =
        when (this) {
            2 -> Severity.Verbose
            3 -> Severity.Debug
            4 -> Severity.Info
            5 -> Severity.Warn
            6 -> Severity.Error
            else -> Severity.Assert
        }
}
