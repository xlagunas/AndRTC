package cat.xlagunas.test.utils

import assertk.assertThat
import assertk.assertions.hasMessage
import assertk.assertions.isInstanceOf
import assertk.assertions.messageContains
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Test
import org.junit.runner.Description
import org.junit.runners.model.Statement

/** JVM only: there [Dispatchers.Main] does not exist outside the rule, while iOS always has a real one. */
class CoreTestRuleMainDispatcherTest {
    @Test
    fun givenFailingTest_whenRuleFinishes_thenMainDispatcherReset() {
        val failing =
            object : Statement() {
                override fun evaluate() = throw IllegalStateException("boom")
            }

        val failure = runCatching { CoreTestRule().apply(failing, Description.EMPTY).evaluate() }.exceptionOrNull()
        val afterReset = runCatching { runBlocking { withContext(Dispatchers.Main) {} } }.exceptionOrNull()

        assertThat(failure!!).isInstanceOf(IllegalStateException::class)
        assertThat(failure).hasMessage("boom")
        assertThat(afterReset!!).isInstanceOf(IllegalStateException::class)
        assertThat(afterReset).messageContains("Main")
    }
}
