package cat.xlagunas.test.utils

import assertk.assertThat
import assertk.assertions.hasMessage
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isSameInstanceAs
import assertk.assertions.isTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CoreTestRuleTest {
    private val rule = CoreTestRule()

    @Test
    fun givenRule_whenRunning_thenMainDispatcherIsTestDispatcher() =
        rule.wrap {
            runTest(rule.testDispatcher) {
                var ranOnMain = false

                withContext(Dispatchers.Main) { ranOnMain = true }

                assertThat(ranOnMain).isTrue()
            }
        }

    @Test
    fun givenRule_thenCoroutineDispatchersAreTestDispatcher() {
        assertThat(rule.dispatchers.io).isSameInstanceAs(rule.testDispatcher)
        assertThat(rule.dispatchers.main).isSameInstanceAs(rule.testDispatcher)
        assertThat(rule.dispatchers.default).isSameInstanceAs(rule.testDispatcher)
    }

    @Test
    fun givenJobInTestScope_whenRuleFinishes_thenJobCancelled() {
        val testRule = CoreTestRule()
        lateinit var job: Job
        val test = {
            job = testRule.testScope.launch { awaitCancellation() }
        }

        testRule.wrap(test)

        assertThat(job.isCancelled).isTrue()
    }

    @Test
    fun givenFailingTestWithJobInTestScope_whenRuleFinishes_thenOriginalFailurePropagates() {
        val testRule = CoreTestRule()
        lateinit var job: Job
        val test = {
            job = testRule.testScope.launch { awaitCancellation() }
            throw IllegalStateException("boom")
        }

        val failure = runCatching { testRule.wrap(test) }.exceptionOrNull()

        assertThat(failure!!).isInstanceOf(IllegalStateException::class)
        assertThat(failure).hasMessage("boom")
        assertThat(job.isCancelled).isTrue()
    }

    @Test
    fun givenStandardTestDispatcher_whenLaunchOnMain_thenRunsOnlyAfterAdvance() {
        val dispatcher = StandardTestDispatcher()
        val standardRule = CoreTestRule(dispatcher)
        var ran = false
        var ranBeforeAdvance = true

        val test = {
            CoroutineScope(Dispatchers.Main).launch { ran = true }
            ranBeforeAdvance = ran
            dispatcher.scheduler.advanceUntilIdle()
        }
        standardRule.wrap(test)

        assertThat(ranBeforeAdvance).isFalse()
        assertThat(ran).isTrue()
    }
}
