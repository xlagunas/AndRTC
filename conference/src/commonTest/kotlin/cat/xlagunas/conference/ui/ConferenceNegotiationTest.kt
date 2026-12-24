package cat.xlagunas.conference.ui

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import assertk.assertions.isTrue
import cat.xlagunas.conference.domain.CallPhase
import cat.xlagunas.conference.domain.MediaRequest
import cat.xlagunas.conference.domain.PeerStatus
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

/** The call with the real negotiation underneath: only signaling and WebRTC ([FakePeerEngine]) are fakes. */
class ConferenceNegotiationTest {
    private val rule = CoreTestRule()
    private val backend = FakeBackend()
    private val harness = ConferenceCoreHarness(backend, rule)
    private val signaling = harness.signaling
    private val engine = harness.engine
    private val viewModel by lazy { harness.negotiatingViewModel() }
    private val media = MediaRequest(audio = true, video = true)

    private val caller = UserSession("caller")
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
    fun givenAnOffer_whenTheAnswerIsReady_thenItIsAppliedAndSent() =
        callTest {
            viewModel.onStart(media)

            receiveOffer(caller)
            assertThat(signaling.sentAnswers).isEmpty()
            engine.peer("caller").completeRemoteDescription()
            engine.peer("caller").completeSdp()

            assertThat(engine.peer("caller").events)
                .containsExactly("send", "showVideo", "setRemote:offer", "createAnswer", "setLocal:answer-to-caller")
            val answer = signaling.sentAnswers.single()
            assertThat(answer.receiver.getId()).isEqualTo("caller")
            assertThat(answer.answer).isEqualTo(Sdp(SdpType.ANSWER, "answer-to-caller"))
        }

    @Test
    fun givenANewUser_whenTheOfferIsReady_thenItIsAppliedAndSent() =
        callTest {
            viewModel.onStart(media)

            signaling.newSession.receive(joiner)
            assertThat(signaling.sentOffers).isEmpty()
            engine.peer("joiner").completeSdp()

            assertThat(engine.peer("joiner").events)
                .containsExactly("send", "showVideo", "createOffer", "setLocal:offer-to-joiner")
            val offer = signaling.sentOffers.single()
            assertThat(offer.receiver.getId()).isEqualTo("joiner")
            assertThat(offer.offer).isEqualTo(Sdp(SdpType.OFFER, "offer-to-joiner"))
        }

    @Test
    fun givenAnOffer_whenCandidatesArriveBeforeItIsAccepted_thenTheyAreAppliedInOrderOnceItIs() =
        callTest {
            viewModel.onStart(media)

            receiveOffer(caller)
            receiveCandidate(caller, "early-1")
            receiveCandidate(caller, "early-2")
            engine.peer("caller").completeRemoteDescription()
            receiveCandidate(caller, "late")

            assertThat(engine.peer("caller").iceCandidates()).containsExactly("ice:early-1", "ice:early-2", "ice:late")
        }

    @Test
    fun givenOurOffer_whenCandidatesArriveBeforeTheAnswerIsAccepted_thenTheyAreAppliedOnceItIs() =
        callTest {
            viewModel.onStart(media)

            signaling.newSession.receive(joiner)
            engine.peer("joiner").completeSdp()
            receiveCandidate(joiner, "early")
            signaling.answers.receive(AnswerMessage(joiner, Sdp(SdpType.ANSWER, "answer")))
            assertThat(engine.peer("joiner").iceCandidates()).isEmpty()
            engine.peer("joiner").completeRemoteDescription()

            assertThat(engine.peer("joiner").events.takeLast(2)).containsExactly("setRemote:answer", "ice:early")
        }

    @Test
    fun givenAPeer_whenItsConnectionGathersACandidate_thenItIsSentToThatPeer() =
        callTest {
            viewModel.onStart(media)
            receiveOffer(caller)

            engine.peer("caller").gatherIceCandidate(IceCandidate("0", 0, "local"))

            val sent = signaling.sentIceCandidates.single()
            assertThat(sent.receiver.getId() to sent.iceCandidate).isEqualTo("caller" to IceCandidate("0", 0, "local"))
        }

    @Test
    fun givenTwoPeers_whenConnected_thenBothGetTheSameMediaOpenedOnce() =
        callTest {
            viewModel.onStart(media)

            receiveOffer(caller)
            signaling.newSession.receive(joiner)

            listOf("caller", "joiner").forEach { peerId ->
                val sent = engine.peer(peerId).sentMedia
                assertThat(sent?.video).isNotNull().isSameInstanceAs(engine.camera!!)
                assertThat(sent?.audio).isNotNull().isSameInstanceAs(engine.microphone)
            }
            assertThat(engine.cameraOpenings).isEqualTo(1)
            assertThat(engine.microphoneOpenings).isEqualTo(1)
        }

    @Test
    fun givenNoCamera_whenAPeerConnects_thenOnlyAudioIsSent() =
        callTest {
            engine.camera = null
            viewModel.onStart(media)

            receiveOffer(caller)

            assertThat(engine.peer("caller").sentMedia?.video).isNull()
            assertThat(engine.peer("caller").sentMedia?.audio).isNotNull().isSameInstanceAs(engine.microphone)
        }

    @Test
    fun givenMutedBeforeTheStart_whenTheMediaOpens_thenItOpensDisabled() =
        callTest {
            viewModel.toggleMicrophone()
            viewModel.toggleCamera()

            viewModel.onStart(media)

            assertThat(engine.microphone.enabled).isEqualTo(false)
            assertThat(engine.camera?.enabled).isEqualTo(false)
        }

    @Test
    fun givenInCall_whenTheControlsAreUsed_thenTheyReachTheSharedMedia() =
        callTest {
            viewModel.onStart(media)
            assertThat(engine.microphone.enabled).isEqualTo(true)
            assertThat(engine.camera?.enabled).isEqualTo(true)

            viewModel.toggleMicrophone()
            viewModel.toggleCamera()
            viewModel.flipCamera()

            assertThat(engine.microphone.enabled).isEqualTo(false)
            assertThat(engine.camera?.enabled).isEqualTo(false)
            assertThat(engine.camera?.switches).isEqualTo(1)
        }

    @Test
    fun givenAParticipant_whenShown_thenItsVideoIsTheOneItsConnectionDeliversTo() =
        callTest {
            viewModel.onStart(media)

            receiveOffer(caller)

            val shown = viewModel.remoteParticipants.value.single().video
            assertThat(shown).isSameInstanceAs(engine.peer("caller").video!!)
            assertThat(viewModel.localVideo.value).isEqualTo(LocalVideoState.Ready(engine.localVideo))
        }

    @Test
    fun givenTwoPeers_whenOneFails_thenOnlyItsConnectionClosesAndItsVideoStops() =
        callTest {
            viewModel.onStart(media)
            receiveOffer(caller)
            receiveOffer(joiner)
            val callerVideo = engine.peer("caller").video as FakeRemoteVideo
            val joinerVideo = engine.peer("joiner").video as FakeRemoteVideo

            engine.peer("caller").reportStatus(PeerStatus.FAILED)

            assertThat(engine.peer("caller").events.last()).isEqualTo("close")
            assertThat(callerVideo.detached).isTrue()
            assertThat(engine.peer("joiner").events.contains("close")).isFalse()
            assertThat(joinerVideo.detached).isFalse()
        }

    @Test
    fun givenAPeerThatLeft_whenItCallsAgain_thenItsCandidatesWaitForTheNewOffer() =
        callTest {
            viewModel.onStart(media)
            receiveOffer(joiner)
            receiveOffer(caller)
            engine.peer("caller").completeRemoteDescription()
            engine.peer("caller").reportStatus(PeerStatus.FAILED)

            receiveOffer(caller)
            receiveCandidate(caller, "new")
            assertThat(engine.peers("caller").size).isEqualTo(2)
            assertThat(engine.peer("caller").iceCandidates()).isEmpty()
            engine.peer("caller").completeRemoteDescription()

            assertThat(engine.peer("caller").iceCandidates()).containsExactly("ice:new")
        }

    @Test
    fun givenAPeerThatLeft_whenItsOfferIsReadyAfterwards_thenTheClosedConnectionIsNotUsed() =
        callTest {
            viewModel.onStart(media)
            receiveOffer(caller)
            signaling.newSession.receive(joiner)
            engine.peer("joiner").reportStatus(PeerStatus.FAILED)

            // The fake fails the test if the closed connection is used.
            engine.peer("joiner").completeSdp()

            assertThat(engine.peer("joiner").events.last()).isEqualTo("close")
        }

    @Test
    fun givenInCall_whenHangingUp_thenEveryConnectionClosesOnceAndTheMediaIsFreed() =
        callTest {
            viewModel.onStart(media)
            receiveOffer(caller)
            receiveOffer(joiner)

            viewModel.hangUp()

            assertThat(viewModel.state.value.phase).isInstanceOf(CallPhase.Ended::class)
            listOf("caller", "joiner").forEach { peerId ->
                assertThat(engine.peer(peerId).events.count { it == "close" }).isEqualTo(1)
            }
            assertThat(engine.camera?.disposals).isEqualTo(1)
            assertThat(engine.microphone.disposals).isEqualTo(1)
        }

    @Test
    fun givenAConnectionThatCannotBeCreated_whenAUserJoins_thenThereIsNoParticipantAndNoOffer() =
        callTest {
            engine.failsToCreatePeers = true
            viewModel.onStart(media)

            signaling.newSession.receive(joiner)

            assertThat(viewModel.remoteParticipants.value).isEmpty()
            assertThat(signaling.sentOffers).isEmpty()
            assertThat(viewModel.state.value.phase).isEqualTo(CallPhase.Ringing)
        }

    private fun receiveOffer(from: Session) = signaling.offers.receive(OfferMessage(from, Sdp(SdpType.OFFER, "offer")))

    private fun receiveCandidate(
        from: Session,
        sdp: String,
    ) = signaling.iceCandidates.receive(IceCandidateMessage(from, IceCandidate("0", 0, sdp)))

    private fun FakePeer.iceCandidates() = events.filter { it.startsWith("ice:") }
}
