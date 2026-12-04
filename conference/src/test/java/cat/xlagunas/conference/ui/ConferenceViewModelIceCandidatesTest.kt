package cat.xlagunas.conference.ui

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import cat.xlagunas.signaling.data.UserSession
import cat.xlagunas.signaling.domain.AnswerMessage
import cat.xlagunas.signaling.domain.IceCandidateMessage
import cat.xlagunas.signaling.domain.OfferMessage
import cat.xlagunas.signaling.domain.Session
import cat.xlagunas.test.utils.CoreTestRule
import org.junit.Rule
import org.junit.Test
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.SessionDescription

class ConferenceViewModelIceCandidatesTest {
    @get:Rule
    val rule = CoreTestRule()

    private val signaling = FakeSignaling()
    private val repository = FakeConferenceRepository(signaling.newSession.flow())
    private val viewModel =
        ConferenceViewModel(
            conferenceRepository = repository,
            eglContext = EglBase.Context { 0L },
            signaling = signaling,
            roomId = ROOM_ID,
            dispatchers = rule.dispatchers,
        )

    private val caller = UserSession("caller")
    private val firstPeer = UserSession("first")
    private val latePeer = UserSession("late")

    @Test
    fun givenAnOffer_whenTheCallerSendsCandidatesBeforeOurAnswerIsReady_thenAllOfThemAreApplied() {
        viewModel.onStart(MediaConstraints())

        signaling.offers.receive(OfferMessage(caller, sdp(SessionDescription.Type.OFFER)))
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
    fun givenAPeerInTheCall_whenAnotherPeerJoinsLater_thenEachRemoteCandidateIsAppliedOnceToItsPeer() {
        viewModel.onStart(MediaConstraints())

        signaling.newSession.receive(firstPeer)
        signaling.answers.receive(AnswerMessage(firstPeer, sdp(SessionDescription.Type.ANSWER)))
        signaling.iceCandidates.receive(candidate(firstPeer, "first-1"))
        signaling.newSession.receive(latePeer)
        signaling.answers.receive(AnswerMessage(latePeer, sdp(SessionDescription.Type.ANSWER)))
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
    fun givenAPeerConnection_whenLocalCandidatesAreGatheredBeforeTheAnswerIsSent_thenAllOfThemAreSent() {
        viewModel.onStart(MediaConstraints())

        signaling.offers.receive(OfferMessage(caller, sdp(SessionDescription.Type.OFFER)))
        repository.gatherLocalCandidate(caller, "local-1")
        repository.completeAnswer(caller.getId())
        repository.gatherLocalCandidate(caller, "local-2")

        assertThat(signaling.sentIceCandidates.map { it.receiver.getId() to it.iceCandidate.sdp }).containsExactly(
            "caller" to "local-1",
            "caller" to "local-2",
        )
    }

    @Test
    fun givenTheConferenceStarted_whenNoPeerHasSentAnything_thenNoCandidateIsApplied() {
        viewModel.onStart(MediaConstraints())

        assertThat(repository.joinedRooms).containsExactly(ROOM_ID)
        assertThat(repository.addedIceCandidates).isEmpty()
    }

    private fun sdp(type: SessionDescription.Type) = SessionDescription(type, "sdp")

    private fun candidate(
        from: Session,
        sdp: String,
    ) = IceCandidateMessage(from, IceCandidate("0", 0, sdp))

    private companion object {
        const val ROOM_ID = "room"
    }
}
