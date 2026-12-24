package cat.xlagunas.conference.ui

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import cat.xlagunas.conference.domain.CallTarget
import cat.xlagunas.conference.domain.MediaRequest
import cat.xlagunas.signaling.data.UserSession
import cat.xlagunas.signaling.domain.AnswerMessage
import cat.xlagunas.signaling.domain.IceCandidate
import cat.xlagunas.signaling.domain.IceCandidateMessage
import cat.xlagunas.signaling.domain.OfferMessage
import cat.xlagunas.signaling.domain.Sdp
import cat.xlagunas.signaling.domain.SdpType
import cat.xlagunas.signaling.domain.Session
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.http.FakeBackend
import kotlin.test.Test

class ConferenceViewModelIceCandidatesTest {
    private val rule = CoreTestRule()

    private val backend = FakeBackend()

    private val harness = ConferenceCoreHarness(backend, rule)
    private val signaling = harness.signaling
    private val repository = harness.repository
    private val viewModel by lazy { harness.viewModel(CallTarget.Incoming(ROOM_ID)) }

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

    private val caller = UserSession("caller")
    private val firstPeer = UserSession("first")
    private val latePeer = UserSession("late")

    @Test
    fun givenAnOffer_whenTheCallerSendsCandidatesBeforeOurAnswerIsReady_thenAllOfThemAreApplied() =
        callTest {
            viewModel.onStart(MediaRequest(audio = false, video = false))

            signaling.offers.receive(OfferMessage(caller, sdp(SdpType.OFFER)))
            signaling.iceCandidates.receive(candidate(caller, "caller-1"))
            signaling.iceCandidates.receive(candidate(caller, "caller-2"))
            repository.completeAnswer(caller.getId())

            assertThat(signaling.sentAnswers).hasSize(1)
            assertThat(repository.addedIceCandidates).containsExactly(
                "caller" to "caller-1",
                "caller" to "caller-2",
            )
        }

    @Test
    fun givenAPeerInTheCall_whenAnotherPeerJoinsLater_thenEachRemoteCandidateIsAppliedOnceToItsPeer() =
        callTest {
            viewModel.onStart(MediaRequest(audio = false, video = false))

            signaling.newSession.receive(firstPeer)
            signaling.answers.receive(AnswerMessage(firstPeer, sdp(SdpType.ANSWER)))
            signaling.iceCandidates.receive(candidate(firstPeer, "first-1"))
            signaling.newSession.receive(latePeer)
            signaling.answers.receive(AnswerMessage(latePeer, sdp(SdpType.ANSWER)))
            signaling.iceCandidates.receive(candidate(latePeer, "late-1"))
            signaling.iceCandidates.receive(candidate(firstPeer, "first-2"))

            assertThat(signaling.sentOffers.map { it.receiver.getId() }).containsExactly("first", "late")
            assertThat(repository.addedIceCandidates).containsExactly(
                "first" to "first-1",
                "late" to "late-1",
                "first" to "first-2",
            )
        }

    @Test
    fun givenAPeerConnection_whenLocalCandidatesAreGatheredBeforeTheAnswerIsSent_thenAllOfThemAreSent() =
        callTest {
            viewModel.onStart(MediaRequest(audio = false, video = false))

            signaling.offers.receive(OfferMessage(caller, sdp(SdpType.OFFER)))
            repository.gatherLocalCandidate(caller, "local-1")
            repository.completeAnswer(caller.getId())
            repository.gatherLocalCandidate(caller, "local-2")

            assertThat(signaling.sentIceCandidates.map { it.receiver.getId() to it.iceCandidate.sdp }).containsExactly(
                "caller" to "local-1",
                "caller" to "local-2",
            )
        }

    @Test
    fun givenTheConferenceStarted_whenNoPeerHasSentAnything_thenNoCandidateIsApplied() =
        callTest {
            viewModel.onStart(MediaRequest(audio = false, video = false))

            assertThat(repository.joinedRooms).containsExactly(ROOM_ID)
            assertThat(repository.addedIceCandidates).isEmpty()
        }

    private fun sdp(type: SdpType) = Sdp(type, "sdp")

    private fun candidate(
        from: Session,
        sdp: String,
    ) = IceCandidateMessage(from, IceCandidate("0", 0, sdp))

    private companion object {
        const val ROOM_ID = "room"
    }
}
