package cat.xlagunas.conference.ui

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import cat.xlagunas.conference.domain.CallContact
import cat.xlagunas.conference.domain.CallPhase
import cat.xlagunas.conference.domain.CallTarget
import cat.xlagunas.conference.domain.EndReason
import cat.xlagunas.conference.domain.MediaRequest
import cat.xlagunas.conference.domain.PeerStatus
import cat.xlagunas.signaling.data.UserSession
import cat.xlagunas.signaling.domain.OfferMessage
import cat.xlagunas.signaling.domain.Sdp
import cat.xlagunas.signaling.domain.SdpType
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.http.httpError
import cat.xlagunas.test.utils.http.ok
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class ConferenceCallLifecycleTest {
    private val rule = CoreTestRule()

    private val backend = FakeBackend()

    private val harness = ConferenceCoreHarness(backend, rule)
    private val signaling = harness.signaling
    private val repository = harness.repository
    private val viewModel by lazy { harness.viewModel(CallTarget.Incoming("room")) }
    private val media = MediaRequest(audio = true, video = true)

    private val joiner = UserSession("joiner")
    private val caller = UserSession("caller")
    private val third = UserSession("third")

    private val callStart = CallPhase.InCall(Instant.fromEpochMilliseconds(0))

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
    fun givenRinging_whenTheFirstPeerJoins_thenInCallSinceNow() =
        callTest {
            runTest(rule.testDispatcher) {
                viewModel.state.test {
                    assertThat(awaitItem().phase).isEqualTo(CallPhase.Ringing)
                    viewModel.onStart(media)
                    advanceTimeBy(3_000)

                    signaling.newSession.receive(joiner)
                    assertThat(awaitItem().phase).isEqualTo(CallPhase.InCall(Instant.fromEpochMilliseconds(3_000)))

                    viewModel.hangUp()
                    assertThat(awaitItem().phase).isEqualTo(CallPhase.Ended(EndReason.HungUp))
                }
            }
        }

    @Test
    fun givenInCall_whenSixtyFiveSecondsPass_thenElapsedIsSixtyFiveSeconds() =
        callTest {
            runTest(rule.testDispatcher) {
                viewModel.onStart(media)
                assertThat(viewModel.elapsed.value).isEqualTo(Duration.ZERO)
                signaling.newSession.receive(joiner)

                advanceTimeBy(65_000)
                runCurrent()

                assertThat(viewModel.elapsed.value).isEqualTo(65.seconds)
                viewModel.hangUp()
            }
        }

    @Test
    fun givenEnded_whenTimePasses_thenElapsedStops() =
        callTest {
            runTest(rule.testDispatcher) {
                viewModel.onStart(media)
                signaling.newSession.receive(joiner)
                advanceTimeBy(10_000)
                runCurrent()

                viewModel.hangUp()
                advanceTimeBy(10_000)
                runCurrent()

                assertThat(viewModel.elapsed.value).isEqualTo(10.seconds)
            }
        }

    @Test
    fun givenOneToOneCall_whenThePeerLeaves_thenEndsPeerLeft() =
        callTest {
            runTest(rule.testDispatcher) {
                viewModel.state.test {
                    assertThat(awaitItem().phase).isEqualTo(CallPhase.Ringing)
                    viewModel.onStart(media)
                    signaling.newSession.receive(joiner)
                    assertThat(awaitItem().phase).isEqualTo(callStart)

                    repository.reportStatus(joiner, PeerStatus.FAILED)
                    assertThat(awaitItem().phase).isEqualTo(CallPhase.Ended(EndReason.PeerLeft))
                }
                // Ending the call leaves the room: peers closed and local media released.
                assertThat(repository.logouts).isEqualTo(1)
            }
        }

    @Test
    fun givenOneToOneCall_whenThePeerDoesNotReconnectInTime_thenEndsPeerLeft() =
        callTest {
            runTest(rule.testDispatcher) {
                viewModel.state.test {
                    assertThat(awaitItem().phase).isEqualTo(CallPhase.Ringing)
                    viewModel.onStart(media)
                    signaling.newSession.receive(joiner)
                    assertThat(awaitItem().phase).isEqualTo(callStart)

                    repository.reportStatus(joiner, PeerStatus.DISCONNECTED)
                    advanceTimeBy(ConferenceViewModel.PEER_DISCONNECTION_TIMEOUT_MS + 1)
                    assertThat(awaitItem().phase).isEqualTo(CallPhase.Ended(EndReason.PeerLeft))
                }
            }
        }

    @Test
    fun givenOneToOneCall_whenThePeerReconnectsInTime_thenStaysInCall() =
        callTest {
            runTest(rule.testDispatcher) {
                viewModel.onStart(media)
                signaling.newSession.receive(joiner)

                repository.reportStatus(joiner, PeerStatus.DISCONNECTED)
                advanceTimeBy(ConferenceViewModel.PEER_DISCONNECTION_TIMEOUT_MS / 2)
                repository.reportStatus(joiner, PeerStatus.CONNECTED)
                advanceTimeBy(ConferenceViewModel.PEER_DISCONNECTION_TIMEOUT_MS * 2)
                runCurrent()

                assertThat(viewModel.remoteParticipants.value.map { it.sessionId }).containsExactly("joiner")
                assertThat(viewModel.state.value.phase).isEqualTo(callStart)
                assertThat(repository.logouts).isEqualTo(0)
                viewModel.hangUp()
            }
        }

    @Test
    fun givenThreePartyCall_whenOnePeerLeaves_thenStaysInCall() =
        callTest {
            runTest(rule.testDispatcher) {
                viewModel.onStart(media)
                signaling.newSession.receive(joiner)
                signaling.newSession.receive(third)

                repository.reportStatus(joiner, PeerStatus.FAILED)

                assertThat(viewModel.remoteParticipants.value.map { it.sessionId }).containsExactly("third")
                assertThat(viewModel.state.value.phase).isEqualTo(callStart)
                viewModel.hangUp()
            }
        }

    @Test
    fun givenMultiPartyCall_whenAllPeersLeave_thenCallStaysOpen() =
        callTest {
            runTest(rule.testDispatcher) {
                viewModel.onStart(media)
                signaling.newSession.receive(joiner)
                signaling.newSession.receive(caller)

                repository.reportStatus(joiner, PeerStatus.FAILED)
                repository.reportStatus(caller, PeerStatus.CLOSED)

                assertThat(viewModel.remoteParticipants.value).isEmpty()
                assertThat(viewModel.state.value.phase).isEqualTo(callStart)
                assertThat(repository.logouts).isEqualTo(0)
                viewModel.hangUp()
            }
        }

    @Test
    fun givenEndedPeerLeft_whenThePeerJoinsAgain_thenStaysEnded() =
        callTest {
            runTest(rule.testDispatcher) {
                viewModel.onStart(media)
                signaling.newSession.receive(joiner)
                repository.reportStatus(joiner, PeerStatus.FAILED)

                signaling.newSession.receive(joiner)
                runCurrent()

                // Ending the call stops listening to signaling: the returning peer gets no peer connection.
                assertThat(viewModel.remoteParticipants.value).isEmpty()
                assertThat(viewModel.state.value.phase).isEqualTo(CallPhase.Ended(EndReason.PeerLeft))
                assertThat(repository.logouts).isEqualTo(1)
            }
        }

    @Test
    fun givenHungUp_whenAnOfferArrives_thenCreatesNoPeerAndSendsNoAnswer() =
        callTest {
            runTest(rule.testDispatcher) {
                viewModel.onStart(media)
                runCurrent()
                viewModel.hangUp()

                signaling.offers.receive(OfferMessage(caller, Sdp(SdpType.OFFER, "sdp")))
                repository.completeAnswer("caller")
                runCurrent()

                assertThat(viewModel.remoteParticipants.value).isEmpty()
                assertThat(signaling.sentAnswers).isEmpty()
                assertThat(viewModel.state.value.phase).isEqualTo(CallPhase.Ended(EndReason.HungUp))
            }
        }

    @Test
    fun givenHungUp_whenStarted_thenStartsNoMediaAndJoinsNoRoom() =
        callTest {
            runTest(rule.testDispatcher) {
                viewModel.hangUp()

                viewModel.onStart(media)
                runCurrent()

                assertThat(repository.startedMedia).isEmpty()
                assertThat(repository.joinedRooms).isEmpty()
                assertThat(viewModel.state.value.phase).isEqualTo(CallPhase.Ended(EndReason.HungUp))
            }
        }

    @Test
    fun givenIncomingCall_whenNotStarted_thenStartsNoMediaAndJoinsNoRoom() =
        callTest {
            runTest(rule.testDispatcher) {
                // The screen holds an external link until the user confirms: until then nothing starts.
                runCurrent()

                assertThat(repository.startedMedia).isEmpty()
                assertThat(repository.joinedRooms).isEmpty()
                assertThat(viewModel.state.value.phase).isEqualTo(CallPhase.Ringing)
            }
        }

    @Test
    fun givenRingingCall_whenNobodyJoinsFor45Seconds_thenEndsWithNoAnswer() =
        callTest {
            runTest(rule.testDispatcher) {
                val viewModel = ringingOutgoingCall()

                advanceTimeBy(44_999)
                runCurrent()
                assertThat(viewModel.state.value.phase).isEqualTo(CallPhase.Ringing)

                advanceTimeBy(1)
                runCurrent()
                assertThat(viewModel.state.value.phase).isEqualTo(CallPhase.Ended(EndReason.NoAnswer))
                assertThat(repository.logouts).isEqualTo(1)
            }
        }

    @Test
    fun givenRingingCall_whenPeerJoinsBeforeTimeout_thenCallStaysUp() =
        callTest {
            runTest(rule.testDispatcher) {
                val viewModel = ringingOutgoingCall()

                advanceTimeBy(44_000)
                signaling.newSession.receive(joiner)
                advanceTimeBy(16_000)
                runCurrent()

                assertThat(viewModel.state.value.phase)
                    .isEqualTo(CallPhase.InCall(Instant.fromEpochMilliseconds(44_000)))
                assertThat(repository.logouts).isEqualTo(0)
                viewModel.hangUp()
            }
        }

    @Test
    fun givenRingingCall_whenHungUpBeforeTimeout_thenEndReasonStaysHungUp() =
        callTest {
            runTest(rule.testDispatcher) {
                val viewModel = ringingOutgoingCall()

                advanceTimeBy(10_000)
                viewModel.hangUp()
                advanceTimeBy(50_000)
                runCurrent()

                assertThat(viewModel.state.value.phase).isEqualTo(CallPhase.Ended(EndReason.HungUp))
                assertThat(repository.logouts).isEqualTo(1)
            }
        }

    @Test
    fun givenIncomingCall_whenNobodyJoinsFor45Seconds_thenStillRinging() =
        callTest {
            runTest(rule.testDispatcher) {
                viewModel.onStart(media)

                advanceTimeBy(45_000)
                runCurrent()

                assertThat(viewModel.state.value.phase).isEqualTo(CallPhase.Ringing)
                assertThat(repository.logouts).isEqualTo(0)
                viewModel.hangUp()
            }
        }

    /** An outgoing call, created on the backend and ringing in its room, at virtual time zero. */
    private fun ringingOutgoingCall(): ConferenceViewModel {
        backend.respondTo("PUT", "/call/", ok("call/call_created.json"))
        val viewModel = harness.viewModel(CallTarget.Outgoing(CallContact(10, "Jordi", "jordi")))
        viewModel.onStart(media)
        backend.awaitRequest()
        backend.awaitIdle()
        assertThat(viewModel.state.value.phase).isEqualTo(CallPhase.Ringing)
        assertThat(repository.joinedRooms).containsExactly("room-1")
        return viewModel
    }

    @Test
    fun givenCallCreationFails_whenEnded_thenLeavesTheRoom() =
        callTest {
            runTest(rule.testDispatcher) {
                backend.respondTo("PUT", "/call/", httpError(500))
                val viewModel = harness.viewModel(CallTarget.Outgoing(CallContact(10, "Jordi", "jordi")))
                viewModel.state.test {
                    assertThat(awaitItem().phase).isEqualTo(CallPhase.Creating)
                    viewModel.onStart(media)
                    assertThat(awaitItem().phase).isEqualTo(CallPhase.Ended(EndReason.Failed))
                }
                // The local media started with the screen is released.
                assertThat(repository.logouts).isEqualTo(1)
            }
        }
}
