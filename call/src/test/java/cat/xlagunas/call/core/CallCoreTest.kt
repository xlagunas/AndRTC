package cat.xlagunas.call.core

import androidx.lifecycle.viewModelScope
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.startsWith
import cat.xlagunas.call.CallState
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.NavigationCall
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.http.FakeResponse
import cat.xlagunas.test.utils.http.ResponseGate
import cat.xlagunas.test.utils.http.disconnect
import cat.xlagunas.test.utils.http.heldBy
import cat.xlagunas.test.utils.http.httpError
import cat.xlagunas.test.utils.http.malformedJson
import cat.xlagunas.test.utils.http.ok
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class CallCoreTest {
    @get:Rule
    val rule = CoreTestRule()

    @get:Rule
    val backend = FakeBackend()

    private lateinit var harness: CallCoreHarness

    @Before
    fun setUp() {
        harness = CallCoreHarness(backend, rule)
    }

    @After
    fun tearDown() {
        harness.close()
    }

    @Test
    fun givenBackendCreatesCall_whenCreateCall_thenStartedAndNavigatesToRoom() {
        givenBackendCreatesCall()

        runCreateCall(5) {
            assertThat(awaitItem()).isEqualTo(CallState.Creating)
            assertThat(awaitItem()).isEqualTo(CallState.Started)
            assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.StartCall("room-1"))
        }
    }

    @Test
    fun givenBackendCreatesCall_whenCreateCall_thenSendsParticipants() {
        givenBackendCreatesCall()

        runCreateCall(5, 6) {
            assertThat(awaitItem()).isEqualTo(CallState.Creating)
            assertThat(awaitItem()).isEqualTo(CallState.Started)

            val request = backend.awaitRequest()
            assertThat(request.method).isEqualTo("PUT")
            assertThat(request.path).isEqualTo("/call/")
            assertThat(request.body).isEqualTo("""{"participants":[{"id":5},{"id":6}]}""")
        }
    }

    @Test
    fun givenBackendCreatesCall_whenCreateCall_thenSendsJsonContentType() {
        givenBackendCreatesCall()

        runCreateCall(5, 6) {
            assertThat(awaitItem()).isEqualTo(CallState.Creating)
            assertThat(awaitItem()).isEqualTo(CallState.Started)

            assertThat(backend.awaitRequest().header("Content-Type")).isNotNull().startsWith("application/json")
        }
    }

    @Test
    fun givenResponseWithUnknownFields_whenCreateCall_thenStartedAndNavigatesToRoom() {
        backend.respondTo(
            "PUT",
            "/call/",
            FakeResponse(code = 200, body = """{"callId":"room-1","createdAt":1}""", json = true),
        )

        runCreateCall(5) {
            assertThat(awaitItem()).isEqualTo(CallState.Creating)
            assertThat(awaitItem()).isEqualTo(CallState.Started)
            assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.StartCall("room-1"))
        }
    }

    @Test
    fun givenLoggedInUser_whenCreateCall_thenSendsAuthToken() {
        harness.givenLoggedInUser("token-123")
        givenBackendCreatesCall()

        runCreateCall(5) {
            assertThat(awaitItem()).isEqualTo(CallState.Creating)
            assertThat(awaitItem()).isEqualTo(CallState.Started)

            assertThat(backend.awaitRequest().header("Authorization")).isEqualTo("token-123")
        }
    }

    @Test
    fun givenResponseWithoutCallId_whenCreateCall_thenErrorAndNoNavigation() {
        assertCreateCallFailsWith(FakeResponse(code = 200, body = "{}", json = true))
    }

    @Test
    fun givenUnauthorized_whenCreateCall_thenErrorAndNoNavigation() {
        assertCreateCallFailsWith(httpError(401))
    }

    @Test
    fun givenForbidden_whenCreateCall_thenErrorAndNoNavigation() {
        assertCreateCallFailsWith(httpError(403))
    }

    @Test
    fun givenNotFound_whenCreateCall_thenErrorAndNoNavigation() {
        assertCreateCallFailsWith(httpError(404))
    }

    @Test
    fun givenServerError_whenCreateCall_thenErrorAndNoNavigation() {
        assertCreateCallFailsWith(httpError(500))
    }

    @Test
    fun givenDisconnect_whenCreateCall_thenErrorAndNoNavigation() {
        assertCreateCallFailsWith(disconnect())
    }

    @Test
    fun givenMalformedResponse_whenCreateCall_thenErrorAndNoNavigation() {
        assertCreateCallFailsWith(malformedJson())
    }

    @Test
    fun givenCallBeingCreated_whenCreateCallAgain_thenSingleRequestAndSingleCreatingState() {
        val gate = ResponseGate()
        backend.respondTo("PUT", "/call/", ok("call/call_created.json").heldBy(gate))
        runTest {
            val viewModel = harness.callViewModel()
            viewModel.state.test {
                assertThat(awaitItem()).isEqualTo(CallState.Idle)
                viewModel.createCall(listOf(5))
                viewModel.createCall(listOf(5))
                backend.awaitRequest()
                gate.release()

                assertThat(awaitItem()).isEqualTo(CallState.Creating)
                assertThat(awaitItem()).isEqualTo(CallState.Started)
                assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.StartCall("room-1"))
                assertThat(backend.requests).hasSize(1)
            }
        }
    }

    @Test
    fun givenViewModelCleared_whenBackendAnswers_thenStillStartsCall() {
        val gate = ResponseGate()
        backend.respondTo("PUT", "/call/", ok("call/call_created.json").heldBy(gate))
        val viewModel = harness.callViewModel()

        viewModel.createCall(listOf(5))
        backend.awaitRequest()
        // What ViewModel.onCleared does to viewModelScope
        viewModel.viewModelScope.cancel()
        gate.release()

        assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.StartCall("room-1"))
    }

    @Test
    fun givenCallError_whenErrorShown_thenStateIsIdle() =
        runTest {
            backend.respondTo("PUT", "/call/", httpError(500))
            val viewModel = harness.callViewModel()
            viewModel.state.test {
                assertThat(awaitItem()).isEqualTo(CallState.Idle)
                viewModel.createCall(listOf(5))
                assertThat(awaitItem()).isEqualTo(CallState.Creating)
                assertThat(awaitItem()).isEqualTo(CallState.Error)
                viewModel.onCallErrorShown()
                assertThat(awaitItem()).isEqualTo(CallState.Idle)
            }
        }

    private fun assertCreateCallFailsWith(response: FakeResponse) {
        backend.respondTo("PUT", "/call/", response)

        runCreateCall(5) {
            assertThat(awaitItem()).isEqualTo(CallState.Creating)
            assertThat(awaitItem()).isEqualTo(CallState.Error)
            assertThat(harness.navigator.calls.values).isEmpty()
        }
    }

    private fun givenBackendCreatesCall() {
        backend.respondTo("PUT", "/call/", ok("call/call_created.json"))
    }

    private fun runCreateCall(
        vararg ids: Long,
        block: suspend ReceiveTurbine<CallState>.() -> Unit,
    ) = runTest {
        val viewModel = harness.callViewModel()
        viewModel.state.test {
            assertThat(awaitItem()).isEqualTo(CallState.Idle)
            viewModel.createCall(ids.toList())
            block()
        }
    }
}
