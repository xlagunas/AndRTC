package cat.xlagunas.viv.logging

import assertk.assertThat
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.platformLogWriter
import org.junit.After
import org.junit.Before
import org.junit.Test

class LoggingConfigurationTest {
    private lateinit var previous: List<LogWriter>

    @Before
    fun saveWriters() {
        previous = Logger.config.logWriterList
    }

    @After
    fun restoreWriters() {
        Logger.setLogWriters(previous)
    }

    @Test
    fun givenReleaseBuild_whenConfigured_thenNoWriters() {
        configureLogging(debug = false)

        assertThat(Logger.config.logWriterList).isEmpty()
    }

    @Test
    fun givenDebugBuild_whenConfigured_thenSinglePlatformWriter() {
        configureLogging(debug = true)

        assertThat(Logger.config.logWriterList).hasSize(1)
        assertThat(Logger.config.logWriterList.single()::class).isEqualTo(platformLogWriter()::class)
    }
}
