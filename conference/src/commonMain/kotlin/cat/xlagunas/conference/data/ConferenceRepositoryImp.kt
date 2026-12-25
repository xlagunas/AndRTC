package cat.xlagunas.conference.data

import cat.xlagunas.call.IceServer
import cat.xlagunas.conference.domain.ConferenceMedia
import cat.xlagunas.conference.domain.ConferenceRepository
import cat.xlagunas.conference.domain.LocalMediaControls
import cat.xlagunas.conference.domain.MediaRequest
import cat.xlagunas.conference.domain.PeerStatus
import cat.xlagunas.conference.domain.PendingIceCandidates
import cat.xlagunas.conference.video.CallVideo
import cat.xlagunas.conference.video.ConferenceRenderers
import cat.xlagunas.core.di.Feature
import cat.xlagunas.signaling.Signaling
import cat.xlagunas.signaling.domain.IceCandidate
import cat.xlagunas.signaling.domain.Sdp
import cat.xlagunas.signaling.domain.Session
import co.touchlab.kermit.Logger
import dev.zacsweers.metro.Inject
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlin.concurrent.Volatile

private val log = Logger.withTag("ConferenceRepositoryImp")

/** The negotiation with every peer, on top of the platform's [PeerEngine]. */
@Feature
@Inject
class ConferenceRepositoryImp(
    private val engine: PeerEngine,
    private val signaling: Signaling,
) : ConferenceRepository, ConferenceRenderers, LocalMediaControls {
    @Volatile
    private var micEnabled = true

    @Volatile
    private var cameraEnabled = true

    // The toggles are applied as the media opens (so a toggle made before the media opens takes
    // effect then), and every later peer gets the same, already-disabled shared track.
    private val media =
        ConferenceMedia(
            openLocalVideo = { engine.openCamera()?.apply { setEnabled(cameraEnabled) } },
            openLocalAudio = { engine.openMicrophone()?.apply { setEnabled(micEnabled) } },
            newRemoteSink = engine::newRemoteVideo,
        )

    @Volatile
    private var mediaRequest = MediaRequest(audio = true, video = true)

    @Volatile
    private var iceServers = emptyList<IceServer>()

    /** Guards [peers] only: a peer is never called, and above all never closed, while holding it. */
    private val peersLock = SynchronizedObject()
    private val peers = mutableMapOf<String, Peer>()
    private val pendingIceCandidates = PendingIceCandidates<IceCandidate>()

    private fun peer(peerId: String): Peer? = synchronized(peersLock) { peers[peerId] }

    override fun startLocalMedia(request: MediaRequest) {
        mediaRequest = request
        media.localMedia(request)
    }

    override fun useIceServers(servers: List<IceServer>) {
        iceServers = servers
    }

    override fun setMicrophoneEnabled(enabled: Boolean) {
        micEnabled = enabled
        media.withOpenedLocalMedia { it.audio?.setEnabled(enabled) }
    }

    override fun setCameraEnabled(enabled: Boolean) {
        cameraEnabled = enabled
        media.withOpenedLocalMedia { it.video?.setEnabled(enabled) }
    }

    override fun switchCamera() {
        media.withOpenedLocalMedia { it.video?.switchCamera() }
    }

    override fun joinRoom(roomId: String) {
        signaling.joinConference(roomId)
    }

    override fun onNewUser(): Flow<Session> {
        return signaling.onNewSession()
    }

    override suspend fun registerUser() {
    }

    override fun logoutRoom() {
        log.d("Logging out room!")
        synchronized(peersLock) { peers.keys.toList() }.forEach(::closePeer)
        media.release()
    }

    override fun addIceCandidate(
        contact: Session,
        iceCandidate: IceCandidate,
    ) {
        val peerId = contact.getId()
        log.d("Adding Ice candidate for $peerId")
        if (pendingIceCandidates.add(peerId, iceCandidate)) {
            peer(peerId)?.addIceCandidate(iceCandidate)
        } else {
            log.d("Queuing ICE candidate for $peerId until its remote description is set")
        }
    }

    private fun applyQueuedIceCandidates(peerId: String) {
        val queued = pendingIceCandidates.markReady(peerId)
        log.d("Remote description set for $peerId, applying ${queued.size} queued ICE candidates")
        val peer = peer(peerId)
        queued.forEach { peer?.addIceCandidate(it) }
    }

    override fun createPeerConnection(
        user: Session,
        onIceCandidateGenerated: (iceCandidate: Pair<Session, IceCandidate>) -> Unit,
        onStatusChanged: (PeerStatus) -> Unit,
    ): Boolean {
        val peerId = user.getId()
        log.d("Creating peer connection per $peerId")
        val peer = engine.createPeer(peerId, iceServers, { onIceCandidateGenerated(user to it) }, onStatusChanged)
        if (peer == null) {
            log.w("PeerConnection was not correctly instantiated, returned null on creation")
            return false
        }
        synchronized(peersLock) { peers[peerId] = peer }
        val local = media.localMedia(mediaRequest)
        peer.send(local.video, local.audio)
        peer.showVideoOn(media.remoteSink(peerId))
        return true
    }

    override fun removePeer(user: Session) {
        closePeer(user.getId())
        media.removePeer(user.getId())
    }

    /** Closes and forgets [peerId]'s connection and its queued ICE candidates. */
    private fun closePeer(peerId: String) {
        log.d("Removing peer connection of $peerId")
        pendingIceCandidates.remove(peerId)
        synchronized(peersLock) { peers.remove(peerId) }?.close()
    }

    override fun createOffer(
        user: Session,
        mediaRequest: MediaRequest,
    ): Flow<Pair<Session, Sdp>> =
        callbackFlow {
            val peerId = user.getId()
            log.d("Creating offer for $peerId")
            peer(peerId)?.createOffer(mediaRequest) { offer ->
                // Looked up again: the peer may have left meanwhile.
                peer(peerId)?.setLocalDescription(offer)
                launch { send(user to offer) }
            }
            awaitClose()
        }

    override fun handleRemoteOffer(
        contact: Session,
        mediaRequest: MediaRequest,
        sessionDescription: Sdp,
    ): Flow<Pair<Session, Sdp>> =
        callbackFlow {
            val peerId = contact.getId()
            log.d("Handling remote offer from $peerId")
            val peer = peer(peerId)
            peer?.setRemoteDescription(sessionDescription) { applyQueuedIceCandidates(peerId) }
            // Not waiting for the remote description: WebRTC runs both in order.
            peer?.createAnswer(mediaRequest) { answer ->
                log.d("Sending answer message to $peerId")
                peer.setLocalDescription(answer)
                launch { send(contact to answer) }
            }
            awaitClose()
        }

    override fun handleRemoteAnswer(
        contact: Session,
        sessionDescription: Sdp,
    ) {
        val peerId = contact.getId()
        log.d("Handling remote answer for $peerId")
        peer(peerId)?.setRemoteDescription(sessionDescription) { applyQueuedIceCandidates(peerId) }
    }

    override fun localVideo(): CallVideo = engine.localVideo

    override fun remoteVideo(user: Session): CallVideo = media.remoteSink(user.getId())
}
