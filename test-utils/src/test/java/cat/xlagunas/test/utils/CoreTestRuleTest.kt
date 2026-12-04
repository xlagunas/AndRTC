package cat.xlagunas.test.utils

import androidx.lifecycle.MutableLiveData
import assertk.assertThat
import assertk.assertions.hasMessage
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import assertk.assertions.isTrue
import assertk.assertions.messageContains
import io.reactivex.schedulers.Schedulers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Rule
import org.junit.Test
import org.junit.runner.Description
import org.junit.runners.model.Statement
import kotlin.concurrent.thread

@OptIn(ExperimentalCoroutinesApi::class)
class CoreTestRuleTest {
    @get:Rule
    val rule = CoreTestRule()

    @Test
    fun givenRule_whenRunning_thenMainDispatcherIsTestDispatcher() =
        runTest(rule.testDispatcher) {
            var ranOnMain = false

            withContext(Dispatchers.Main) { ranOnMain = true }

            assertThat(ranOnMain).isTrue()
        }

    @Test
    fun givenRule_whenRunning_thenLiveDataSetValueWorksOffMainThread() {
        val liveData = MutableLiveData<String>()
        var error: Throwable? = null

        thread { runCatching { liveData.value = "x" }.onFailure { error = it } }.join()

        assertThat(error).isNull()
        assertThat(liveData.value).isEqualTo("x")
    }

    @Test
    fun givenRule_thenRxSchedulersAreTrampoline() {
        assertThat(rule.rxSchedulers.io).isSameInstanceAs(Schedulers.trampoline())
        assertThat(rule.rxSchedulers.mainThread).isSameInstanceAs(Schedulers.trampoline())
        assertThat(rule.rxSchedulers.computation).isSameInstanceAs(Schedulers.trampoline())
    }

    @Test
    fun givenRule_thenCoroutineDispatchersAreTestDispatcher() {
        assertThat(rule.dispatchers.io).isSameInstanceAs(rule.testDispatcher)
        assertThat(rule.dispatchers.main).isSameInstanceAs(rule.testDispatcher)
        assertThat(rule.dispatchers.default).isSameInstanceAs(rule.testDispatcher)
    }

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

    @Test
    fun givenJobInTestScope_whenRuleFinishes_thenJobCancelled() {
        val testRule = CoreTestRule()
        lateinit var job: Job
        val statement =
            object : Statement() {
                override fun evaluate() {
                    job = testRule.testScope.launch { awaitCancellation() }
                }
            }

        testRule.apply(statement, Description.EMPTY).evaluate()

        assertThat(job.isCancelled).isTrue()
    }

    @Test
    fun givenFailingTestWithJobInTestScope_whenRuleFinishes_thenOriginalFailurePropagates() {
        val testRule = CoreTestRule()
        lateinit var job: Job
        val statement =
            object : Statement() {
                override fun evaluate() {
                    job = testRule.testScope.launch { awaitCancellation() }
                    throw IllegalStateException("boom")
                }
            }

        val failure = runCatching { testRule.apply(statement, Description.EMPTY).evaluate() }.exceptionOrNull()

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

        val statement =
            object : Statement() {
                override fun evaluate() {
                    CoroutineScope(Dispatchers.Main).launch { ran = true }
                    ranBeforeAdvance = ran
                    dispatcher.scheduler.advanceUntilIdle()
                }
            }
        standardRule.apply(statement, Description.EMPTY).evaluate()

        assertThat(ranBeforeAdvance).isFalse()
        assertThat(ran).isTrue()
    }
}
