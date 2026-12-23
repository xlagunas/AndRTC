package cat.xlagunas.conference.ui

import cat.xlagunas.call.IceServer
import cat.xlagunas.conference.domain.ConferenceRepository
import cat.xlagunas.conference.domain.LocalMediaControls
import cat.xlagunas.conference.domain.MediaRequest
import cat.xlagunas.conference.domain.PeerStatus
import cat.xlagunas.conference.video.CallVideo
import cat.xlagunas.conference.video.ConferenceRenderers
import cat.xlagunas.signaling.domain.IceCandidate
import cat.xlagunas.signaling.domain.Sdp
import cat.xlagunas.signaling.domain.SdpType
import cat.xlagunas.signaling.domain.Session
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update

/**
 * Stands in for the WebRTC edge, which needs native code and cannot run on the JVM. Answers are
 * created asynchronously, as `PeerConnection.createAnswer` does: the test decides when with
 * [completeAnswer].
 */
class FakeConferenceRepository(
    private val newSessions: Flow<Session>,
) : ConferenceRepository, ConferenceRenderers, LocalMediaControls {
    val joinedRooms = RecordedList<String>()

    /** The media starts and room joins, in the order they happened. */
    val events = RecordedList<String>()
    val startedMedia: List<MediaRequest>
        get() = _startedMedia
    private val _startedMedia = RecordedList<MediaRequest>()
    val addedIceCandidates = RecordedList<Pair<String, String>>()
    val appliedRemoteAnswers = RecordedList<String>()
    val removedPeers = RecordedList<String>()
    val remoteVideos = ThreadSafeMap<String, CallVideo>()
    var loggedOut = false
        private set

    /** How many times the room was left (peers closed and local media released). */
    val logouts: Int
        get() = _logouts.value
    private val _logouts = MutableStateFlow(0)

    /** Every microphone toggle, in order. */
    val microphoneEnabled: List<Boolean>
        get() = _microphoneEnabled
    private val _microphoneEnabled = RecordedList<Boolean>()

    /** Every camera toggle, in order. */
    val cameraEnabled: List<Boolean>
        get() = _cameraEnabled
    private val _cameraEnabled = RecordedList<Boolean>()

    /** How many times the camera was flipped. */
    val cameraSwitches: Int
        get() = _cameraSwitches.value
    private val _cameraSwitches = MutableStateFlow(0)

    private val pendingAnswers = ThreadSafeMap<String, CompletableDeferred<Sdp>>()
    private val localCandidateCallbacks = ThreadSafeMap<String, (Pair<Session, IceCandidate>) -> Unit>()
    private val statusCallbacks = ThreadSafeMap<String, (PeerStatus) -> Unit>()

    fun completeAnswer(peerId: String) {
        answerFor(peerId).complete(Sdp(SdpType.ANSWER, "answer-to-$peerId"))
    }

    fun gatherLocalCandidate(
        peer: Session,
        sdp: String,
    ) {
        localCandidateCallbacks.getValue(peer.getId()).invoke(peer to IceCandidate("0", 0, sdp))
    }

    /** Reports a connection state change of [peer]'s peer connection, as WebRTC would. */
    fun reportStatus(
        peer: Session,
        status: PeerStatus,
    ) {
        statusCallbacks.getValue(peer.getId()).invoke(status)
    }

    private fun answerFor(peerId: String) = pendingAnswers.getOrPut(peerId) { CompletableDeferred() }

    override fun joinRoom(roomId: String) {
        joinedRooms += roomId
        events += "joinRoom:$roomId"
    }

    override fun startLocalMedia(request: MediaRequest) {
        _startedMedia += request
        events += "startLocalMedia:audio=${request.audio},video=${request.video}"
    }

    override fun setMicrophoneEnabled(enabled: Boolean) {
        _microphoneEnabled += enabled
    }

    override fun setCameraEnabled(enabled: Boolean) {
        _cameraEnabled += enabled
    }

    override fun switchCamera() {
        _cameraSwitches.update { it + 1 }
    }

    override fun useIceServers(servers: List<IceServer>) = Unit

    override suspend fun registerUser() = Unit

    override fun onNewUser(): Flow<Session> = newSessions

    override fun logoutRoom() {
        loggedOut = true
        _logouts.update { it + 1 }
    }

    override fun createPeerConnection(
        user: Session,
        onIceCandidateGenerated: (onIceCandidateGenerated: Pair<Session, IceCandidate>) -> Unit,
        onStatusChanged: (PeerStatus) -> Unit,
    ): Boolean {
        localCandidateCallbacks[user.getId()] = onIceCandidateGenerated
        statusCallbacks[user.getId()] = onStatusChanged
        return true
    }

    override fun removePeer(user: Session) {
        removedPeers += user.getId()
        remoteVideos.remove(user.getId())
    }

    override fun createOffer(
        user: Session,
        mediaRequest: MediaRequest,
    ): Flow<Pair<Session, Sdp>> =
        flowOf(
            user to Sdp(SdpType.OFFER, "offer-to-${user.getId()}"),
        )

    override fun handleRemoteOffer(
        contact: Session,
        mediaRequest: MediaRequest,
        sessionDescription: Sdp,
    ): Flow<Pair<Session, Sdp>> = flow { emit(contact to answerFor(contact.getId()).await()) }

    override fun handleRemoteAnswer(
        contact: Session,
        sessionDescription: Sdp,
    ) {
        appliedRemoteAnswers += contact.getId()
    }

    override fun addIceCandidate(
        contact: Session,
        iceCandidate: IceCandidate,
    ) {
        addedIceCandidates += contact.getId() to iceCandidate.sdp
    }

    /** The single local video, as the real renderers keep one for the camera. */
    val localVideo = FakeCallVideo()

    override fun localVideo(): CallVideo = localVideo

    override fun remoteVideo(user: Session): CallVideo = remoteVideos.getOrPut(user.getId()) { FakeCallVideo() }
}
