package cat.xlagunas.conference.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cat.xlagunas.call.IceServer
import cat.xlagunas.conference.data.Peer
import cat.xlagunas.conference.data.PeerEngine
import cat.xlagunas.conference.data.RemoteVideo
import cat.xlagunas.conference.domain.LocalAudio
import cat.xlagunas.conference.domain.LocalMedia
import cat.xlagunas.conference.domain.LocalVideo
import cat.xlagunas.conference.domain.MediaRequest
import cat.xlagunas.conference.domain.PeerStatus
import cat.xlagunas.signaling.domain.IceCandidate
import cat.xlagunas.signaling.domain.Sdp
import cat.xlagunas.signaling.domain.SdpType

/** Stands in for WebRTC. The test decides when each asynchronous operation of a [FakePeer] finishes. */
class FakePeerEngine : PeerEngine {
    /** Null for a device without a camera. */
    var camera: FakeCamera? = FakeCamera()
    val microphone = FakeMicrophone()
    var cameraOpenings = 0
        private set
    var microphoneOpenings = 0
        private set
    var failsToCreatePeers = false

    /** Every connection created to each peer, in order. */
    private val created = mutableMapOf<String, MutableList<FakePeer>>()

    fun peers(peerId: String): List<FakePeer> = created[peerId].orEmpty()

    /** The latest connection to [peerId]. */
    fun peer(peerId: String): FakePeer = created.getValue(peerId).last()

    override val localVideo = FakeCallVideo()

    override fun openCamera(): LocalVideo? {
        cameraOpenings++
        return camera
    }

    override fun openMicrophone(): LocalAudio {
        microphoneOpenings++
        return microphone
    }

    override fun newRemoteVideo(): RemoteVideo = FakeRemoteVideo()

    override fun createPeer(
        peerId: String,
        iceServers: List<IceServer>,
        onIceCandidate: (IceCandidate) -> Unit,
        onStatusChanged: (PeerStatus) -> Unit,
    ): Peer? {
        if (failsToCreatePeers) return null
        return FakePeer(peerId, iceServers, onIceCandidate, onStatusChanged).also { created.getOrPut(peerId) { mutableListOf() } += it }
    }
}

/**
 * A connection with the rules of the real one: a candidate added before the remote description is
 * accepted, or anything done after closing, fails the test.
 */
class FakePeer(
    private val peerId: String,
    val iceServers: List<IceServer>,
    val gatherIceCandidate: (IceCandidate) -> Unit,
    val reportStatus: (PeerStatus) -> Unit,
) : Peer {
    /** What was asked of the connection, in order. */
    val events = mutableListOf<String>()
    var sentMedia: LocalMedia<LocalVideo, LocalAudio>? = null
        private set
    var video: RemoteVideo? = null
        private set
    private var remoteDescriptionSet = false
    private var closed = false
    private var pendingSdp: (() -> Unit)? = null
    private var pendingRemoteDescription: (() -> Unit)? = null

    private fun record(event: String) {
        check(!closed) { "$event on the closed connection to $peerId" }
        events += event
    }

    /** Finishes the last offer or answer asked for. */
    fun completeSdp() = checkNotNull(pendingSdp).invoke()

    /** Accepts the remote description. */
    fun completeRemoteDescription() {
        remoteDescriptionSet = true
        checkNotNull(pendingRemoteDescription).invoke()
    }

    override fun send(media: LocalMedia<LocalVideo, LocalAudio>) {
        record("send")
        sentMedia = media
    }

    override fun showVideoOn(video: RemoteVideo) {
        record("showVideo")
        this.video = video
    }

    override fun createOffer(
        request: MediaRequest,
        onCreated: (Sdp) -> Unit,
    ) {
        record("createOffer")
        pendingSdp = { onCreated(Sdp(SdpType.OFFER, "offer-to-$peerId")) }
    }

    override fun createAnswer(
        request: MediaRequest,
        onCreated: (Sdp) -> Unit,
    ) {
        check(pendingRemoteDescription != null) { "An answer needs the remote offer first" }
        record("createAnswer")
        pendingSdp = { onCreated(Sdp(SdpType.ANSWER, "answer-to-$peerId")) }
    }

    override fun setLocalDescription(sdp: Sdp) = record("setLocal:${sdp.description}")

    override fun setRemoteDescription(
        sdp: Sdp,
        onSet: () -> Unit,
    ) {
        record("setRemote:${sdp.description}")
        pendingRemoteDescription = onSet
    }

    override fun addIceCandidate(candidate: IceCandidate) {
        check(remoteDescriptionSet) { "${candidate.sdp} added before the remote description" }
        record("ice:${candidate.sdp}")
    }

    override fun close() {
        record("close")
        closed = true
    }
}

class FakeCamera : LocalVideo {
    var enabled: Boolean? = null
        private set
    var switches = 0
        private set
    var disposals = 0
        private set

    override fun setEnabled(enabled: Boolean) {
        this.enabled = enabled
    }

    override fun switchCamera() {
        switches++
    }

    override fun dispose() {
        disposals++
    }
}

class FakeMicrophone : LocalAudio {
    var enabled: Boolean? = null
        private set
    var disposals = 0
        private set

    override fun setEnabled(enabled: Boolean) {
        this.enabled = enabled
    }

    override fun dispose() {
        disposals++
    }
}

class FakeRemoteVideo : RemoteVideo {
    var detached = false
        private set

    @Composable
    override fun Render(
        mediaOverlay: Boolean,
        modifier: Modifier,
    ) = Unit

    override fun detach() {
        detached = true
    }
}
