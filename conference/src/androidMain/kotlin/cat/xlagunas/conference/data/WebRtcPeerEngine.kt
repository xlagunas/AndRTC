package cat.xlagunas.conference.data

import cat.xlagunas.call.IceServer
import cat.xlagunas.conference.data.MediaDataSourceImp.Companion.STREAM_ID
import cat.xlagunas.conference.domain.LocalAudio
import cat.xlagunas.conference.domain.LocalMedia
import cat.xlagunas.conference.domain.LocalVideo
import cat.xlagunas.conference.domain.MediaRequest
import cat.xlagunas.conference.domain.PeerStatus
import cat.xlagunas.conference.video.CallVideo
import cat.xlagunas.conference.video.WebRtcCallVideo
import cat.xlagunas.core.di.Feature
import cat.xlagunas.signaling.domain.IceCandidate
import cat.xlagunas.signaling.domain.Sdp
import dev.zacsweers.metro.Inject
import org.webrtc.EglBase
import org.webrtc.Logging
import org.webrtc.MediaStreamTrack
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.SessionDescription
import org.webrtc.VideoTrack

/** [PeerEngine] on the WebRTC library for Android. */
@Feature
@Inject
class WebRtcPeerEngine(
    private val peerConnectionFactory: PeerConnectionFactory,
    private val rtcConfiguration: PeerConnection.RTCConfiguration,
    private val mediaDataSource: MediaDataSourceImp,
    private val eglContext: EglBase.Context,
) : PeerEngine {
    override val localVideo: CallVideo = WebRtcCallVideo(mediaDataSource.proxyLocalVideoSink, eglContext)

    override fun openCamera(): LocalVideo? = mediaDataSource.openCameraVideo()

    override fun openMicrophone(): LocalAudio = mediaDataSource.openMicrophoneAudio()

    override fun newRemoteVideo(): RemoteVideo = WebRtcCallVideo(ProxyVideoSink(), eglContext)

    override fun createPeer(
        peerId: String,
        iceServers: List<IceServer>,
        onIceCandidate: (IceCandidate) -> Unit,
        onStatusChanged: (PeerStatus) -> Unit,
    ): Peer? {
        val observer = VivPeerConnectionObserver(peerId, { onIceCandidate(it.toDomain()) }, onStatusChanged)
        rtcConfiguration.iceServers = iceServers.map { it.toWebRtc() }
        val connection = peerConnectionFactory.createPeerConnection(rtcConfiguration, observer) ?: return null
        Logging.enableLogToDebugOutput(Logging.Severity.LS_INFO)
        return WebRtcPeer(peerId, connection)
    }
}

private class WebRtcPeer(
    private val peerId: String,
    private val connection: PeerConnection,
) : Peer {
    override fun send(media: LocalMedia<LocalVideo, LocalAudio>) {
        media.video?.let { connection.addTrack((it as CameraVideo).track, listOf(STREAM_ID)) }
        media.audio?.let { connection.addTrack((it as MicrophoneAudio).track, listOf(STREAM_ID)) }
    }

    override fun showVideoOn(video: RemoteVideo) {
        val track =
            connection.transceivers.first { it.mediaType == MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO }
                .receiver.track() as VideoTrack
        track.setEnabled(true)
        track.addSink((video as WebRtcCallVideo).sink)
    }

    override fun createOffer(
        request: MediaRequest,
        onCreated: (Sdp) -> Unit,
    ) = connection.createOffer(createObserver(onCreated), request.toMediaConstraints())

    override fun createAnswer(
        request: MediaRequest,
        onCreated: (Sdp) -> Unit,
    ) = connection.createAnswer(createObserver(onCreated), request.toMediaConstraints())

    override fun setLocalDescription(sdp: Sdp) = connection.setLocalDescription(object : VivSdpObserver(peerId) {}, sdp.toWebRtc())

    override fun setRemoteDescription(
        sdp: Sdp,
        onSet: () -> Unit,
    ) {
        val observer =
            object : VivSdpObserver(peerId) {
                override fun onSetSuccess() {
                    super.onSetSuccess()
                    onSet()
                }
            }
        connection.setRemoteDescription(observer, sdp.toWebRtc())
    }

    override fun addIceCandidate(candidate: IceCandidate) {
        connection.addIceCandidate(candidate.toWebRtc())
    }

    /** Disposing on the WebRTC signaling thread, where the observers are called, deadlocks. */
    override fun close() = connection.dispose()

    private fun createObserver(onCreated: (Sdp) -> Unit) =
        object : VivSdpObserver(peerId) {
            override fun onCreateSuccess(sessionDescription: SessionDescription) {
                super.onCreateSuccess(sessionDescription)
                onCreated(sessionDescription.toDomain())
            }
        }
}
