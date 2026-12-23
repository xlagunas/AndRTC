package cat.xlagunas.conference.ui

import androidx.lifecycle.viewModelScope
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.startsWith
import cat.xlagunas.conference.domain.CallContact
import cat.xlagunas.conference.domain.CallPhase
import cat.xlagunas.conference.domain.CallTarget
import cat.xlagunas.conference.domain.EndReason
import cat.xlagunas.conference.domain.MediaRequest
import cat.xlagunas.test.utils.CoreTestRule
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
import kotlin.test.Test

class ConferenceCallCreationTest {
    private val rule = CoreTestRule()

    private val backend = FakeBackend()

    private val harness = ConferenceCoreHarness(backend, rule)

    private val jordi = CallContact(10, "Jordi", "jordi")
    private val media = MediaRequest(audio = true, video = true)

    private fun callTest(test: () -> Unit) =
        rule.wrap {
            backend.wrap {
                try {
                    test()
                } finally {
                    harness.close()
                }
            }
        }

    @Test
    fun givenBackendCreatesCall_whenStart_thenRingsAndJoinsTheCreatedRoom() =
        callTest {
            givenBackendCreatesCall()

            startOutgoingCall {
                assertThat(awaitItem().phase).isEqualTo(CallPhase.Creating)
                assertThat(awaitItem().phase).isEqualTo(CallPhase.Ringing)
                assertThat(harness.repository.joinedRooms).containsExactly("room-1")
            }
        }

    @Test
    fun givenBackendCreatesCall_whenStart_thenSendsContactAsParticipant() =
        callTest {
            givenBackendCreatesCall()

            startOutgoingCall {
                assertThat(awaitItem().phase).isEqualTo(CallPhase.Creating)
                assertThat(awaitItem().phase).isEqualTo(CallPhase.Ringing)

                val request = backend.awaitRequest()
                assertThat(request.method).isEqualTo("PUT")
                assertThat(request.path).isEqualTo("/call/")
                assertThat(request.body).isEqualTo("""{"participants":[{"id":10}]}""")
            }
        }

    @Test
    fun givenBackendCreatesCall_whenStart_thenSendsJsonContentType() =
        callTest {
            givenBackendCreatesCall()

            startOutgoingCall {
                assertThat(awaitItem().phase).isEqualTo(CallPhase.Creating)
                assertThat(awaitItem().phase).isEqualTo(CallPhase.Ringing)

                assertThat(backend.awaitRequest().header("Content-Type")).isNotNull().startsWith("application/json")
            }
        }

    @Test
    fun givenResponseWithUnknownFields_whenStart_thenJoinsTheRoom() =
        callTest {
            backend.respondTo(
                "PUT",
                "/call/",
                FakeResponse(code = 200, body = """{"callId":"room-1","createdAt":1}""", json = true),
            )

            startOutgoingCall {
                assertThat(awaitItem().phase).isEqualTo(CallPhase.Creating)
                assertThat(awaitItem().phase).isEqualTo(CallPhase.Ringing)
                assertThat(harness.repository.joinedRooms).containsExactly("room-1")
            }
        }

    @Test
    fun givenLoggedInUser_whenStart_thenSendsAuthToken() =
        callTest {
            harness.givenLoggedInUser("token-123")
            givenBackendCreatesCall()

            startOutgoingCall {
                assertThat(awaitItem().phase).isEqualTo(CallPhase.Creating)
                assertThat(awaitItem().phase).isEqualTo(CallPhase.Ringing)

                assertThat(backend.awaitRequest().header("Authorization")).isEqualTo("token-123")
            }
        }

    @Test
    fun givenOutgoingCall_whenCreated_thenStateCarriesTheContact() =
        callTest {
            givenBackendCreatesCall()

            startOutgoingCall {
                assertThat(awaitItem()).isEqualTo(CallUiState(CallPhase.Creating, jordi))
                assertThat(awaitItem()).isEqualTo(CallUiState(CallPhase.Ringing, jordi))
            }
        }

    @Test
    fun givenNoCallId_whenStart_thenEndsFailedAndJoinsNoRoom() =
        callTest {
            assertStartFailsWith(FakeResponse(code = 200, body = "{}", json = true))
        }

    @Test
    fun givenUnauthorized_whenStart_thenEndsFailedAndJoinsNoRoom() =
        callTest {
            assertStartFailsWith(httpError(401))
        }

    @Test
    fun givenForbidden_whenStart_thenEndsFailedAndJoinsNoRoom() =
        callTest {
            assertStartFailsWith(httpError(403))
        }

    @Test
    fun givenNotFound_whenStart_thenEndsFailedAndJoinsNoRoom() =
        callTest {
            assertStartFailsWith(httpError(404))
        }

    @Test
    fun givenServerError_whenStart_thenEndsFailedAndJoinsNoRoom() =
        callTest {
            assertStartFailsWith(httpError(500))
        }

    @Test
    fun givenDisconnect_whenStart_thenEndsFailedAndJoinsNoRoom() =
        callTest {
            assertStartFailsWith(disconnect())
        }

    @Test
    fun givenMalformedBody_whenStart_thenEndsFailedAndJoinsNoRoom() =
        callTest {
            assertStartFailsWith(malformedJson())
        }

    @Test
    fun givenCallBeingCreated_whenStartAgain_thenSingleRequest() =
        callTest {
            val gate = ResponseGate()
            backend.respondTo("PUT", "/call/", ok("call/call_created.json").heldBy(gate))

            runTest(rule.testDispatcher) {
                val viewModel = harness.viewModel(CallTarget.Outgoing(jordi))
                viewModel.state.test {
                    assertThat(awaitItem().phase).isEqualTo(CallPhase.Creating)
                    // The permissions result, or a recreation, starts the call again.
                    viewModel.onStart(media)
                    viewModel.onStart(media)
                    backend.awaitRequest()
                    gate.release()

                    assertThat(awaitItem().phase).isEqualTo(CallPhase.Ringing)
                    assertThat(backend.requests).hasSize(1)
                    assertThat(harness.repository.startedMedia).containsExactly(media)
                    assertThat(harness.repository.joinedRooms).containsExactly("room-1")
                    // Virtual time may now run into the ringing timeout.
                    cancelAndIgnoreRemainingEvents()
                }
            }
        }

    @Test
    fun givenCallBeingCreated_whenViewModelCleared_thenJoinsNoRoom() =
        callTest {
            val gate = ResponseGate()
            backend.respondTo("PUT", "/call/", ok("call/call_created.json").heldBy(gate))
            val viewModel = harness.viewModel(CallTarget.Outgoing(jordi))

            viewModel.onStart(media)
            backend.awaitRequest()
            // What ViewModel.onCleared does to viewModelScope
            viewModel.viewModelScope.cancel()
            gate.release()
            backend.awaitIdle()

            assertThat(harness.repository.joinedRooms).isEmpty()
        }

    @Test
    fun givenIncomingCall_whenStart_thenJoinsTheRoomWithoutCreatingACall() =
        callTest {
            runTest(rule.testDispatcher) {
                val viewModel = harness.viewModel(CallTarget.Incoming("room-9"))
                viewModel.state.test {
                    val first = awaitItem()
                    assertThat(first.phase).isEqualTo(CallPhase.Ringing)
                    assertThat(first.contact).isNull()

                    viewModel.onStart(media)

                    assertThat(harness.repository.joinedRooms).containsExactly("room-9")
                    backend.awaitIdle()
                    assertThat(backend.requests).isEmpty()
                }
            }
        }

    private fun assertStartFailsWith(response: FakeResponse) {
        backend.respondTo("PUT", "/call/", response)

        startOutgoingCall {
            assertThat(awaitItem().phase).isEqualTo(CallPhase.Creating)
            assertThat(awaitItem().phase).isEqualTo(CallPhase.Ended(EndReason.Failed))
            assertThat(harness.repository.joinedRooms).isEmpty()
        }
    }

    private fun givenBackendCreatesCall() {
        backend.respondTo("PUT", "/call/", ok("call/call_created.json"))
    }

    private fun startOutgoingCall(block: suspend ReceiveTurbine<CallUiState>.() -> Unit) =
        runTest(rule.testDispatcher) {
            val viewModel = harness.viewModel(CallTarget.Outgoing(jordi))
            viewModel.state.test {
                viewModel.onStart(media)
                block()
                // A call left ringing: virtual time may now run into the ringing timeout.
                cancelAndIgnoreRemainingEvents()
            }
        }
}
