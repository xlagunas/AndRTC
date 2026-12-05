package cat.xlagunas.conference.domain

import cat.xlagunas.conference.domain.model.ProxyVideoSink
import cat.xlagunas.signaling.domain.Session
import kotlinx.coroutines.flow.Flow
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.SessionDescription

interface ConferenceRepository {
    fun joinRoom(roomId: String)

    suspend fun registerUser()

    fun onNewUser(): Flow<Session>

    /** Closes every peer connection and frees the camera. */
    fun logoutRoom()

    /**
     * Creates [user]'s peer connection, sending the shared local video to it and its remote video
     * to [getRemoteRenderer]. [onStatusChanged] is called on the WebRTC signaling thread. Returns
     * false when the peer connection could not be created.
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
        mediaConstraints: MediaConstraints,
    ): Flow<Pair<Session, SessionDescription>>

    fun handleRemoteOffer(
        contact: Session,
        mediaConstraints: MediaConstraints,
        sessionDescription: SessionDescription,
    ): Flow<Pair<Session, SessionDescription>>

    fun handleRemoteAnswer(
        contact: Session,
        sessionDescription: SessionDescription,
    )

    /** Applies [iceCandidate] now, or once [contact]'s remote description is set if it arrived earlier. */
    fun addIceCandidate(
        contact: Session,
        iceCandidate: IceCandidate,
    )

    fun getLocalRenderer(): ProxyVideoSink

    /** The sink [user]'s remote video is delivered to. */
    fun getRemoteRenderer(user: Session): ProxyVideoSink
}
