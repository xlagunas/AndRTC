package cat.xlagunas.conference.ui

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import cat.xlagunas.conference.domain.CallContact
import cat.xlagunas.conference.domain.CallPhase
import cat.xlagunas.conference.domain.CallTarget
import cat.xlagunas.conference.domain.EndReason
import cat.xlagunas.conference.domain.MediaRequest
import cat.xlagunas.signaling.data.UserSession
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.http.ResponseGate
import cat.xlagunas.test.utils.http.heldBy
import cat.xlagunas.test.utils.http.ok
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.time.Instant

class ConferenceCallControlsTest {
    private val rule = CoreTestRule()

    private val backend = FakeBackend()

    private val harness = ConferenceCoreHarness(backend, rule)
    private val repository = harness.repository
    private val media = MediaRequest(audio = true, video = true)
    private val joiner = UserSession("joiner")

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
    fun givenStarted_whenToggleMicrophone_thenMicOffThenOnAndTrackFollows() =
        callTest {
            runTest(rule.testDispatcher) {
                val viewModel = harness.viewModel()
                viewModel.state.test {
                    assertThat(awaitItem().micOn).isTrue()
                    viewModel.onStart(media)

                    viewModel.toggleMicrophone()
                    assertThat(awaitItem().micOn).isFalse()
                    viewModel.toggleMicrophone()
                    assertThat(awaitItem().micOn).isTrue()
                }
                assertThat(repository.microphoneEnabled).containsExactly(false, true)
            }
        }

    @Test
    fun givenStarted_whenToggleCamera_thenCameraOffThenOnAndTrackFollows() =
        callTest {
            runTest(rule.testDispatcher) {
                val viewModel = harness.viewModel()
                viewModel.state.test {
                    assertThat(awaitItem().cameraOn).isTrue()
                    viewModel.onStart(media)

                    viewModel.toggleCamera()
                    assertThat(awaitItem().cameraOn).isFalse()
                    viewModel.toggleCamera()
                    assertThat(awaitItem().cameraOn).isTrue()
                }
                assertThat(repository.cameraEnabled).containsExactly(false, true)
            }
        }

    @Test
    fun givenStarted_whenFlipCamera_thenCameraSwitched() =
        callTest {
            runTest(rule.testDispatcher) {
                val viewModel = harness.viewModel()
                viewModel.onStart(media)

                viewModel.flipCamera()

                assertThat(repository.cameraSwitches).isEqualTo(1)
                assertThat(viewModel.state.value).isEqualTo(CallUiState(CallPhase.Ringing, contact = null))
            }
        }

    @Test
    fun givenControlsVisible_whenToggleControls_thenHiddenThenShown() =
        callTest {
            runTest(rule.testDispatcher) {
                val viewModel = harness.viewModel()
                viewModel.state.test {
                    assertThat(awaitItem().controlsVisible).isTrue()

                    viewModel.toggleControls()
                    assertThat(awaitItem().controlsVisible).isFalse()
                    viewModel.toggleControls()
                    assertThat(awaitItem().controlsVisible).isTrue()
                }
            }
        }

    @Test
    fun givenInCall_whenHangUp_thenLeavesTheRoomAndEndsHungUp() =
        callTest {
            runTest(rule.testDispatcher) {
                val viewModel = harness.viewModel()
                viewModel.state.test {
                    assertThat(awaitItem().phase).isEqualTo(CallPhase.Ringing)
                    viewModel.onStart(media)
                    harness.signaling.newSession.receive(joiner)
                    assertThat(awaitItem().phase).isEqualTo(CallPhase.InCall(Instant.fromEpochMilliseconds(0)))

                    viewModel.hangUp()
                    assertThat(awaitItem().phase).isEqualTo(CallPhase.Ended(EndReason.HungUp))
                    // Hanging up again (a double tap) leaves the room only once.
                    viewModel.hangUp()
                }
                assertThat(repository.logouts).isEqualTo(1)
            }
        }

    @Test
    fun givenCallBeingCreated_whenHangUp_thenEndsHungUpAndJoinsNoRoom() =
        callTest {
            val gate = ResponseGate()
            backend.respondTo("PUT", "/call/", ok("call/call_created.json").heldBy(gate))
            val viewModel = harness.viewModel(CallTarget.Outgoing(CallContact(10, "Jordi", "jordi")))

            viewModel.onStart(media)
            backend.awaitRequest()
            viewModel.hangUp()
            gate.release()
            backend.awaitIdle()

            assertThat(repository.joinedRooms).isEmpty()
            assertThat(viewModel.state.value.phase).isEqualTo(CallPhase.Ended(EndReason.HungUp))
            assertThat(repository.logouts).isEqualTo(1)
        }

    @Test
    fun givenEnded_whenToggleMicrophone_thenNothingChanges() =
        callTest {
            runTest(rule.testDispatcher) {
                val viewModel = harness.viewModel()
                viewModel.onStart(media)
                viewModel.hangUp()

                viewModel.toggleMicrophone()
                viewModel.toggleCamera()
                viewModel.flipCamera()

                assertThat(repository.microphoneEnabled).isEmpty()
                assertThat(repository.cameraEnabled).isEmpty()
                assertThat(repository.cameraSwitches).isEqualTo(0)
                assertThat(viewModel.state.value)
                    .isEqualTo(CallUiState(CallPhase.Ended(EndReason.HungUp), contact = null))
            }
        }
}
