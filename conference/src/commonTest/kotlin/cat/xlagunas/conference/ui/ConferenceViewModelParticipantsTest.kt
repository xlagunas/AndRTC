package cat.xlagunas.conference.ui

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotSameInstanceAs
import assertk.assertions.isSameInstanceAs
import cat.xlagunas.conference.domain.CallTarget
import cat.xlagunas.conference.domain.MediaRequest
import cat.xlagunas.conference.domain.PeerStatus
import cat.xlagunas.signaling.data.UserSession
import cat.xlagunas.signaling.domain.OfferMessage
import cat.xlagunas.signaling.domain.Sdp
import cat.xlagunas.signaling.domain.SdpType
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.http.FakeBackend
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ConferenceViewModelParticipantsTest {
    private val rule = CoreTestRule()

    private val backend = FakeBackend()

    private val harness = ConferenceCoreHarness(backend, rule)
    private val signaling = harness.signaling
    private val repository = harness.repository
    private val viewModel by lazy { harness.viewModel(CallTarget.Incoming("room")) }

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

    private val joiner = UserSession("joiner")
    private val caller = UserSession("caller")
    private val third = UserSession("third")

    private val participantIds by lazy { viewModel.remoteParticipants.map { participants -> participants.map { it.sessionId } } }

    /**
     * Waits, with Turbine's timeout, until the attendee count is [count]. The count is derived on
     * another coroutine (here another thread), so it can lag behind the participants.
     */
    private suspend fun awaitAttendees(count: Int) {
        viewModel.conferenceAttendees.filter { it == count }.test {
            assertThat(awaitItem()).isEqualTo(count)
        }
    }

    @Test
    fun givenAConference_whenPeersJoinAndCallUs_thenEachBecomesAParticipantInJoinOrder() =
        callTest {
            runTest(rule.testDispatcher) {
                viewModel.onStart(MediaRequest(audio = false, video = false))

                participantIds.test {
                    assertThat(awaitItem()).isEmpty()
                    signaling.newSession.receive(joiner)
                    assertThat(awaitItem()).containsExactly("joiner")
                    signaling.offers.receive(OfferMessage(caller, Sdp(SdpType.OFFER, "sdp")))
                    assertThat(awaitItem()).containsExactly("joiner", "caller")
                }
                awaitAttendees(2)
                // The call is still on: hang up to stop its elapsed-time ticker, or runTest never idles.
                viewModel.hangUp()
            }
        }

    @Test
    fun givenNoMediaRequested_whenNothingStarts_thenThereAreNoAttendees() =
        callTest {
            assertThat(viewModel.conferenceAttendees.value).isEqualTo(0)
        }

    @Test
    fun givenAConference_whenPeersJoinAndLeave_thenTheAttendeesCountFollowsTheParticipants() =
        callTest {
            runTest(rule.testDispatcher) {
                viewModel.onStart(MediaRequest(audio = false, video = false))

                viewModel.conferenceAttendees.test {
                    assertThat(awaitItem()).isEqualTo(0)
                    signaling.newSession.receive(joiner)
                    assertThat(awaitItem()).isEqualTo(1)
                    signaling.offers.receive(OfferMessage(caller, Sdp(SdpType.OFFER, "sdp")))
                    assertThat(awaitItem()).isEqualTo(2)
                    repository.reportStatus(joiner, PeerStatus.FAILED)
                    assertThat(awaitItem()).isEqualTo(1)
                    repository.reportStatus(caller, PeerStatus.CLOSED)
                    assertThat(awaitItem()).isEqualTo(0)
                }
                assertThat(viewModel.remoteParticipants.value).isEmpty()
                // The call is still on: hang up to stop its elapsed-time ticker, or runTest never idles.
                viewModel.hangUp()
            }
        }

    @Test
    fun givenTwoParticipants_whenTheirVideoArrives_thenEachHasItsOwnSinkFromTheRepository() =
        callTest {
            viewModel.onStart(MediaRequest(audio = false, video = false))

            signaling.newSession.receive(joiner)
            signaling.newSession.receive(third)

            val (first, second) = viewModel.remoteParticipants.value
            assertThat(first.video).isSameInstanceAs(repository.remoteVideos.getValue("joiner"))
            assertThat(second.video).isSameInstanceAs(repository.remoteVideos.getValue("third"))
            assertThat(second.video).isNotSameInstanceAs(first.video)
        }

    @Test
    fun givenThreeParticipants_whenTheMiddleOneFails_thenOnlyItIsRemovedAndItsPeerConnectionClosed() =
        callTest {
            runTest(rule.testDispatcher) {
                viewModel.onStart(MediaRequest(audio = false, video = false))
                signaling.newSession.receive(joiner)
                signaling.newSession.receive(caller)
                signaling.newSession.receive(third)
                // The count also passes through 2 while the peers join: let it settle before removing one.
                awaitAttendees(3)

                participantIds.test {
                    assertThat(awaitItem()).containsExactly("joiner", "caller", "third")
                    repository.reportStatus(caller, PeerStatus.FAILED)
                    assertThat(awaitItem()).containsExactly("joiner", "third")
                }
                assertThat(repository.removedPeers).containsExactly("caller")
                awaitAttendees(2)
                // The call is still on: hang up to stop its elapsed-time ticker, or runTest never idles.
                viewModel.hangUp()
            }
        }

    @Test
    fun givenARemovedParticipant_whenItsPeerConnectionThenReportsClosed_thenItIsRemovedOnlyOnce() =
        callTest {
            viewModel.onStart(MediaRequest(audio = false, video = false))
            signaling.newSession.receive(joiner)

            repository.reportStatus(joiner, PeerStatus.FAILED)
            repository.reportStatus(joiner, PeerStatus.CLOSED)

            assertThat(viewModel.remoteParticipants.value).isEmpty()
            assertThat(repository.removedPeers).containsExactly("joiner")
        }

    @Test
    fun givenADisconnectedParticipant_whenItDoesNotReconnectInTime_thenItIsRemoved() =
        callTest {
            runTest(rule.testDispatcher) {
                viewModel.onStart(MediaRequest(audio = false, video = false))
                signaling.newSession.receive(joiner)

                repository.reportStatus(joiner, PeerStatus.DISCONNECTED)
                advanceTimeBy(ConferenceViewModel.PEER_DISCONNECTION_TIMEOUT_MS - 1)
                runCurrent()
                assertThat(repository.removedPeers).isEmpty()

                advanceTimeBy(2)
                runCurrent()
                assertThat(viewModel.remoteParticipants.value).isEmpty()
                assertThat(repository.removedPeers).containsExactly("joiner")
            }
        }

    @Test
    fun givenADisconnectedParticipant_whenItReconnectsInTime_thenItStays() =
        callTest {
            runTest(rule.testDispatcher) {
                viewModel.onStart(MediaRequest(audio = false, video = false))
                signaling.newSession.receive(joiner)

                repository.reportStatus(joiner, PeerStatus.DISCONNECTED)
                advanceTimeBy(ConferenceViewModel.PEER_DISCONNECTION_TIMEOUT_MS / 2)
                repository.reportStatus(joiner, PeerStatus.CONNECTED)
                advanceTimeBy(ConferenceViewModel.PEER_DISCONNECTION_TIMEOUT_MS * 2)
                runCurrent()

                assertThat(viewModel.remoteParticipants.value.map { it.sessionId }).containsExactly("joiner")
                assertThat(repository.removedPeers).isEmpty()
                // The call is still on: hang up to stop its elapsed-time ticker, or runTest never idles.
                viewModel.hangUp()
            }
        }

    @Test
    fun givenAParticipantThatLeft_whenItJoinsAgain_thenItGetsANewParticipant() =
        callTest {
            viewModel.onStart(MediaRequest(audio = false, video = false))
            // Multi-party, so the call stays open when one peer leaves (a 1:1 call would end).
            signaling.newSession.receive(third)
            signaling.newSession.receive(joiner)
            val firstVideo = viewModel.remoteParticipants.value.single { it.sessionId == "joiner" }.video

            repository.reportStatus(joiner, PeerStatus.FAILED)
            signaling.newSession.receive(joiner)

            val rejoined = viewModel.remoteParticipants.value.single { it.sessionId == "joiner" }
            assertThat(rejoined.video).isNotSameInstanceAs(firstVideo)
            assertThat(viewModel.remoteParticipants.value.map { it.sessionId }).containsExactly("third", "joiner")
            viewModel.hangUp()
        }
}
