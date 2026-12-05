package cat.xlagunas.conference.data

import cat.xlagunas.conference.domain.PeerStatus
import cat.xlagunas.signaling.domain.Session
import co.touchlab.kermit.Logger
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.RtpReceiver

private val log = Logger.withTag("VivPeerConnectionObserver")

class VivPeerConnectionObserver(
    private val user: Session,
    private val onIceCandidate: (iceCandidate: Pair<Session, IceCandidate>) -> Unit,
    private val onStatusChanged: (PeerStatus) -> Unit,
) : PeerConnection.Observer {
    override fun onConnectionChange(newState: PeerConnection.PeerConnectionState) {
        log.i("onConnectionChange for user ${user.getId()} to state ${newState.name}")
        when (newState) {
            PeerConnection.PeerConnectionState.CONNECTED -> PeerStatus.CONNECTED
            PeerConnection.PeerConnectionState.DISCONNECTED -> PeerStatus.DISCONNECTED
            PeerConnection.PeerConnectionState.FAILED -> PeerStatus.FAILED
            PeerConnection.PeerConnectionState.CLOSED -> PeerStatus.CLOSED
            PeerConnection.PeerConnectionState.NEW, PeerConnection.PeerConnectionState.CONNECTING -> null
        }?.let(onStatusChanged)
    }

    override fun onIceCandidate(p0: IceCandidate) {
        log.i("New ice candidate gathered for ${user.getId()}")
        onIceCandidate.invoke(Pair(user, p0))
    }

    override fun onDataChannel(p0: DataChannel) {
        log.i("incoming data from dataChannel: $p0 from ${user.getId()}")
    }

    override fun onIceConnectionReceivingChange(p0: Boolean) {
        log.i("onIceConnectionReceivingChange for user ${user.getId()} to state $p0")
    }

    override fun onIceConnectionChange(p0: PeerConnection.IceConnectionState) {
        log.i("onIceConnectionChange for user ${user.getId()} to state ${p0.name}")
    }

    override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState) {
        log.i("onIceGatheringChange for user ${user.getId()} to state ${p0.name}")
    }

    override fun onAddStream(p0: MediaStream) {
    }

    override fun onSignalingChange(p0: PeerConnection.SignalingState) {
        log.i("Signaling change for ${user.getId()}: ${p0.name}")
    }

    override fun onIceCandidatesRemoved(p0: Array<out IceCandidate>) {
        log.i("Ice candidate removed for customer ${user.getId()}")
    }

    override fun onRemoveStream(p0: MediaStream) {
    }

    override fun onRenegotiationNeeded() {
    }

    override fun onAddTrack(
        p0: RtpReceiver,
        p1: Array<out MediaStream>,
    ) {
        log.i("received onAddTrack message")
    }
}
