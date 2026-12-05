package cat.xlagunas.conference.ui

import cat.xlagunas.conference.domain.ConferenceRepository
import cat.xlagunas.conference.domain.PeerStatus
import cat.xlagunas.conference.domain.model.ProxyVideoSink
import cat.xlagunas.signaling.domain.Session
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.SessionDescription
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Stands in for the WebRTC edge, which needs native code and cannot run on the JVM. Answers are
 * created asynchronously, as `PeerConnection.createAnswer` does: the test decides when with
 * [completeAnswer].
 */
class FakeConferenceRepository(
    private val newSessions: Flow<Session>,
) : ConferenceRepository {
    val joinedRooms = CopyOnWriteArrayList<String>()
    val addedIceCandidates = CopyOnWriteArrayList<Pair<String, String>>()
    val appliedRemoteAnswers = CopyOnWriteArrayList<String>()
    val removedPeers = CopyOnWriteArrayList<String>()
    val remoteSinks = ConcurrentHashMap<String, ProxyVideoSink>()
    var loggedOut = false
        private set

    private val pendingAnswers = ConcurrentHashMap<String, CompletableDeferred<SessionDescription>>()
    private val localCandidateCallbacks = ConcurrentHashMap<String, (Pair<Session, IceCandidate>) -> Unit>()
    private val statusCallbacks = ConcurrentHashMap<String, (PeerStatus) -> Unit>()

    fun completeAnswer(peerId: String) {
        answerFor(peerId).complete(SessionDescription(SessionDescription.Type.ANSWER, "answer-to-$peerId"))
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
    }

    override suspend fun registerUser() = Unit

    override fun onNewUser(): Flow<Session> = newSessions

    override fun logoutRoom() {
        loggedOut = true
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
        mediaConstraints: MediaConstraints,
    ): Flow<Pair<Session, SessionDescription>> =
        flowOf(
            user to SessionDescription(SessionDescription.Type.OFFER, "offer-to-${user.getId()}"),
        )

    override fun handleRemoteOffer(
        contact: Session,
        mediaConstraints: MediaConstraints,
        sessionDescription: SessionDescription,
    ): Flow<Pair<Session, SessionDescription>> = flow { emit(contact to answerFor(contact.getId()).await()) }

    override fun handleRemoteAnswer(
        contact: Session,
        sessionDescription: SessionDescription,
    ) {
        appliedRemoteAnswers += contact.getId()
    }

    override fun addIceCandidate(
        contact: Session,
        iceCandidate: IceCandidate,
    ) {
        addedIceCandidates += contact.getId() to iceCandidate.sdp
    }

    override fun getLocalRenderer(): ProxyVideoSink = ProxyVideoSink()

    override fun getRemoteRenderer(user: Session): ProxyVideoSink = remoteSinks.getOrPut(user.getId()) { ProxyVideoSink() }
}
