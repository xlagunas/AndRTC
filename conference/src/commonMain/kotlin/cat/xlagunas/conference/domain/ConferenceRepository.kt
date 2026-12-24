package cat.xlagunas.conference.domain

import cat.xlagunas.call.IceServer
import cat.xlagunas.signaling.domain.IceCandidate
import cat.xlagunas.signaling.domain.Sdp
import cat.xlagunas.signaling.domain.Session
import kotlinx.coroutines.flow.Flow

interface ConferenceRepository {
    fun joinRoom(roomId: String)

    /**
     * Remembers [request] as the media every peer connection sends, and opens it now, so the own
     * camera shows before any peer joins.
     */
    fun startLocalMedia(request: MediaRequest)

    /** Every peer connection created from now on uses [servers]. Without them, only peers on the same network connect. */
    fun useIceServers(servers: List<IceServer>)

    suspend fun registerUser()

    fun onNewUser(): Flow<Session>

    /** Closes every peer connection and frees the camera. */
    fun logoutRoom()

    /**
     * Creates [user]'s peer connection, sending it the shared local media started with [startLocalMedia].
     * [onStatusChanged] is called on the WebRTC signaling thread. Returns false when the peer
     * connection could not be created.
     */
    fun createPeerConnection(
        user: Session,
        onIceCandidateGenerated: (onIceCandidateGenerated: Pair<Session, IceCandidate>) -> Unit,
        onStatusChanged: (PeerStatus) -> Unit,
    ): Boolean

    /** Closes [user]'s peer connection and drops its queued ICE candidates and remote video sink. */
    fun removePeer(user: Session)

    fun createOffer(
        user: Session,
        mediaRequest: MediaRequest,
    ): Flow<Pair<Session, Sdp>>

    fun handleRemoteOffer(
        contact: Session,
        mediaRequest: MediaRequest,
        sessionDescription: Sdp,
    ): Flow<Pair<Session, Sdp>>

    fun handleRemoteAnswer(
        contact: Session,
        sessionDescription: Sdp,
    )

    /** Applies [iceCandidate] now, or once [contact]'s remote description is set if it arrived earlier. */
    fun addIceCandidate(
        contact: Session,
        iceCandidate: IceCandidate,
    )
}
