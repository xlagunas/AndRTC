package cat.xlagunas.user.core

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isFalse
import assertk.assertions.isLessThan
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.http.ResponseGate
import cat.xlagunas.test.utils.http.heldBy
import cat.xlagunas.test.utils.http.ok
import cat.xlagunas.test.utils.recordStates
import cat.xlagunas.user.login.LoginState
import kotlin.test.Test
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

class UserCoreHarnessTest {
    private val rule = CoreTestRule()
    private val backend = FakeBackend()

    private lateinit var harness: UserCoreHarness

    private fun coreTest(test: () -> Unit) =
        rule.wrap {
            backend.wrap {
                harness = UserCoreHarness(backend, rule)
                try {
                    test()
                } finally {
                    harness.close()
                }
            }
        }

    @Test
    fun givenNoRequests_whenAwaitHttpIdle_thenReturnsImmediately() =
        coreTest {
            val elapsed = measureTime { harness.awaitHttpIdle(timeout = 10.seconds) }

            assertThat(elapsed).isLessThan(5.seconds)
            assertThat(backend.requests).isEmpty()
        }

    @Test
    fun givenSuccessfulLogin_whenAwaitHttpIdle_thenAllThreeRequestsDone() =
        coreTest {
            givenBackendAcceptsLogin()

            harness.loginViewModel().login("anna", "secret")
            harness.awaitHttpIdle()

            assertThat(backend.requests.map { it.path }).containsExactly("/auth", "/user/", "/token/")
        }

    @Test
    fun givenRequestHeld_whenHarnessClosedThenReleased_thenStatesStopAtLoadingAndNoNavigation() =
        coreTest {
            val gate = ResponseGate()
            givenBackendAcceptsLogin()
            backend.respondTo("POST", "/auth", ok("user/auth_token.json").heldBy(gate))
            val viewModel = harness.loginViewModel()
            val states = recordStates(viewModel.loginState, rule.testScope)
            viewModel.login("anna", "secret")
            backend.awaitRequest()

            harness.close()
            gate.release()
            harness.awaitHttpIdle()

            assertThat(states.values).containsExactly(LoginState.Idle, LoginState.Loading)
            states.close()
            assertThat(harness.navigator.calls.values).isEmpty()
            assertThat(backend.requests.map { it.path }).containsExactly("/auth")
        }

    @Test
    fun givenLoginRequestHeld_whenHarnessClosed_thenNoAuthTokenLeft() =
        coreTest {
            val gate = ResponseGate()
            givenBackendAcceptsLogin()
            backend.respondTo("GET", "/user/", ok("user/user_anna.json").heldBy(gate))
            harness.loginViewModel().login("anna", "secret")
            backend.awaitRequest()
            backend.awaitRequest()

            harness.close()
            gate.release()
            harness.awaitHttpIdle()

            assertThat(harness.dataStore.isAuthTokenAvailable()).isFalse()
        }

    private fun givenBackendAcceptsLogin() {
        backend.respondTo("POST", "/auth", ok("user/auth_token.json"))
        backend.respondTo("GET", "/user/", ok("user/user_anna.json"))
        backend.respondTo("PUT", "/token/", ok())
    }
}
