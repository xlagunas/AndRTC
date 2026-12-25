package cat.xlagunas.conference.data

import cat.xlagunas.call.IceServer
import cat.xlagunas.conference.domain.LocalAudio
import cat.xlagunas.conference.domain.LocalVideo
import cat.xlagunas.conference.domain.MediaRequest
import cat.xlagunas.conference.domain.PeerStatus
import cat.xlagunas.conference.domain.RemoteVideoSink
import cat.xlagunas.conference.video.CallVideo
import cat.xlagunas.signaling.domain.IceCandidate
import cat.xlagunas.signaling.domain.Sdp

/**
 * The WebRTC of one platform: the local media and the peer connections. It only does what it is
 * told; [ConferenceRepositoryImp] decides the order. Callbacks may arrive on any thread.
 */
interface PeerEngine {
    /** The own camera, once [openCamera] opened it. */
    val localVideo: CallVideo

    /** Opens the camera and starts capturing; null when the device has none. Called once per conference. */
    fun openCamera(): LocalVideo?

    /** Opens the microphone. Called once per conference. */
    fun openMicrophone(): LocalAudio?

    /** A new video for a remote peer, empty until [Peer.showVideoOn]. */
    fun newRemoteVideo(): RemoteVideo

    /** Creates the connection to [peerId], reachable through [iceServers]; null when it could not be created. */
    fun createPeer(
        peerId: String,
        iceServers: List<IceServer>,
        onIceCandidate: (IceCandidate) -> Unit,
        onStatusChanged: (PeerStatus) -> Unit,
    ): Peer?
}

/** A remote peer's video: what the screen draws and where its connection delivers it. */
interface RemoteVideo : CallVideo, RemoteVideoSink

/** The connection to one remote peer. The media and videos it gets come from the same [PeerEngine]. */
interface Peer {
    /** Sends the local media to the peer; null for the kinds that are not sent. */
    fun send(
        video: LocalVideo?,
        audio: LocalAudio?,
    )

    /** Shows the peer's video on [video]; call it after [send]. */
    fun showVideoOn(video: RemoteVideo)

    fun createOffer(
        request: MediaRequest,
        onCreated: (Sdp) -> Unit,
    )

    fun createAnswer(
        request: MediaRequest,
        onCreated: (Sdp) -> Unit,
    )

    fun setLocalDescription(sdp: Sdp)

    /** [onSet] is only called when [sdp] was accepted. */
    fun setRemoteDescription(
        sdp: Sdp,
        onSet: () -> Unit,
    )

    /** Fails before the remote description is set. */
    fun addIceCandidate(candidate: IceCandidate)

    /** Closes the connection. Never call it from a callback of the engine: it deadlocks. */
    fun close()
}
