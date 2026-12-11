package cat.xlagunas.conference.ui

import cat.xlagunas.conference.data.ConferenceRenderers
import cat.xlagunas.conference.data.ProxyVideoSink
import cat.xlagunas.conference.domain.ConferenceRepository
import cat.xlagunas.conference.domain.LocalMediaControls
import cat.xlagunas.conference.domain.MediaRequest
import cat.xlagunas.conference.domain.PeerStatus
import cat.xlagunas.signaling.domain.IceCandidate
import cat.xlagunas.signaling.domain.Sdp
import cat.xlagunas.signaling.domain.SdpType
import cat.xlagunas.signaling.domain.Session
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/**
 * Stands in for the WebRTC edge, which needs native code and cannot run on the JVM. Answers are
 * created asynchronously, as `PeerConnection.createAnswer` does: the test decides when with
 * [completeAnswer].
 */
class FakeConferenceRepository(
    private val newSessions: Flow<Session>,
) : ConferenceRepository, ConferenceRenderers, LocalMediaControls {
    val joinedRooms = CopyOnWriteArrayList<String>()

    /** The media starts and room joins, in the order they happened. */
    val events = CopyOnWriteArrayList<String>()
    val startedMedia: List<MediaRequest>
        get() = _startedMedia
    private val _startedMedia = CopyOnWriteArrayList<MediaRequest>()
    val addedIceCandidates = CopyOnWriteArrayList<Pair<String, String>>()
    val appliedRemoteAnswers = CopyOnWriteArrayList<String>()
    val removedPeers = CopyOnWriteArrayList<String>()
    val remoteSinks = ConcurrentHashMap<String, ProxyVideoSink>()
    var loggedOut = false
        private set

    /** How many times the room was left (peers closed and local media released). */
    val logouts: Int
        get() = _logouts.get()
    private val _logouts = AtomicInteger()

    /** Every microphone toggle, in order. */
    val microphoneEnabled: List<Boolean>
        get() = _microphoneEnabled
    private val _microphoneEnabled = CopyOnWriteArrayList<Boolean>()

    /** Every camera toggle, in order. */
    val cameraEnabled: List<Boolean>
        get() = _cameraEnabled
    private val _cameraEnabled = CopyOnWriteArrayList<Boolean>()

    /** How many times the camera was flipped. */
    val cameraSwitches: Int
        get() = _cameraSwitches.get()
    private val _cameraSwitches = AtomicInteger()

    private val pendingAnswers = ConcurrentHashMap<String, CompletableDeferred<Sdp>>()
    private val localCandidateCallbacks = ConcurrentHashMap<String, (Pair<Session, IceCandidate>) -> Unit>()
    private val statusCallbacks = ConcurrentHashMap<String, (PeerStatus) -> Unit>()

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
        _cameraSwitches.incrementAndGet()
    }

    override suspend fun registerUser() = Unit

    override fun onNewUser(): Flow<Session> = newSessions

    override fun logoutRoom() {
        loggedOut = true
        _logouts.incrementAndGet()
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
        remoteSinks.remove(user.getId())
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

    /** The single local video sink, as the real renderers keep one for the camera. */
    val localSink = ProxyVideoSink()

    override fun getLocalRenderer(): ProxyVideoSink = localSink

    override fun getRemoteRenderer(user: Session): ProxyVideoSink = remoteSinks.getOrPut(user.getId()) { ProxyVideoSink() }
}
