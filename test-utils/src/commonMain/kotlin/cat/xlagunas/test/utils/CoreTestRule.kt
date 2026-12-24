package cat.xlagunas.test.utils

import cat.xlagunas.core.scheduler.CoroutineDispatchers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

/**
 * Owns everything asynchronous in a core test: the coroutine main dispatcher, the injected
 * dispatchers and the test scope.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CoreTestRule(
    val testDispatcher: TestDispatcher = UnconfinedTestDispatcher(),
) : TestLifecycle() {
    /** Dispatchers to inject where production uses [CoroutineDispatchers]; all run on [testDispatcher]. */
    val dispatchers = CoroutineDispatchers(testDispatcher, testDispatcher, testDispatcher)

    /** Scope to inject where production uses the application scope. */
    val testScope = TestScope(testDispatcher)

    override fun wrap(test: () -> Unit) {
        Dispatchers.setMain(testDispatcher)
        try {
            test()
        } finally {
            testScope.cancel()
            Dispatchers.resetMain()
        }
    }
}
