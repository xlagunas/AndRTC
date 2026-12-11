package cat.xlagunas.conference.data

import cat.xlagunas.conference.data.MediaDataSourceImp.Companion.STREAM_ID
import cat.xlagunas.conference.domain.ConferenceMedia
import cat.xlagunas.conference.domain.ConferenceRepository
import cat.xlagunas.conference.domain.LocalMediaControls
import cat.xlagunas.conference.domain.MediaRequest
import cat.xlagunas.conference.domain.PeerStatus
import cat.xlagunas.core.di.Feature
import cat.xlagunas.signaling.SocketIOSignaling
import cat.xlagunas.signaling.domain.IceCandidate
import cat.xlagunas.signaling.domain.Sdp
import cat.xlagunas.signaling.domain.Session
import co.touchlab.kermit.Logger
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import org.webrtc.MediaStreamTrack
import org.webrtc.PeerConnection
import org.webrtc.VideoTrack
import javax.inject.Inject

private val log = Logger.withTag("ConferenceRepositoryImp")

@Feature
class ConferenceRepositoryImp
    @Inject
    constructor(
        private val peerConnectionDataSource: PeerConnectionDataSource,
        private val mediaSourceDataSource: MediaDataSourceImp,
        private val signaling: SocketIOSignaling,
    ) : ConferenceRepository, ConferenceRenderers, LocalMediaControls {
        @Volatile
        private var micEnabled = true

        @Volatile
        private var cameraEnabled = true

        // The toggles are applied as the media opens (so a toggle made before the media opens takes
        // effect then), and every later peer gets the same, already-disabled shared track.
        private val media =
            ConferenceMedia(
                openLocalVideo = { mediaSourceDataSource.openCameraVideo()?.apply { setEnabled(cameraEnabled) } },
                openLocalAudio = { mediaSourceDataSource.openMicrophoneAudio().apply { setEnabled(micEnabled) } },
                newRemoteSink = ::ProxyVideoSink,
            )

        @Volatile
        private var mediaRequest = MediaRequest(audio = true, video = true)

        override fun startLocalMedia(request: MediaRequest) {
            mediaRequest = request
            media.localMedia(request)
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
            peerConnectionDataSource.removeAllPeerConnections()
            media.release()
        }

        override fun addIceCandidate(
            contact: Session,
            iceCandidate: IceCandidate,
        ) {
            log.d("Adding Ice candidate for ${contact.getId()}")
            peerConnectionDataSource.addIceCandidate(contact.getId(), iceCandidate.toWebRtc())
        }

        override fun createPeerConnection(
            user: Session,
            onIceCandidateGenerated: (iceCandidate: Pair<Session, IceCandidate>) -> Unit,
            onStatusChanged: (PeerStatus) -> Unit,
        ): Boolean {
            val peer =
                peerConnectionDataSource.createPeerConnection(
                    user,
                    { (session, candidate) -> onIceCandidateGenerated(session to candidate.toDomain()) },
                    onStatusChanged,
                )
            if (peer == null) {
                log.w("PeerConnection was not correctly instantiated, returned null on creation")
                return false
            }
            val localMedia = media.localMedia(mediaRequest)
            localMedia.video?.let { peer.addTrack(it.track, listOf(STREAM_ID)) }
            localMedia.audio?.let { peer.addTrack(it.track, listOf(STREAM_ID)) }
            setupRemoteTrack(user, peer)
            return true
        }

        override fun removePeer(user: Session) {
            peerConnectionDataSource.removePeerConnection(user.getId())
            media.removePeer(user.getId())
        }

        private fun setupRemoteTrack(
            user: Session,
            peer: PeerConnection,
        ) {
            val remoteVideoTrack = getRemoteVideoTrack(peer)
            remoteVideoTrack.setEnabled(true)
            remoteVideoTrack.addSink(media.remoteSink(user.getId()))
        }

        override fun createOffer(
            user: Session,
            mediaRequest: MediaRequest,
        ): Flow<Pair<Session, Sdp>> =
            callbackFlow {
                peerConnectionDataSource.createOffer(
                    user.getId(),
                    mediaRequest.toMediaConstraints(),
                ) { sessionDescription ->
                    launch { send(Pair(user, sessionDescription.toDomain())) }
                }
                awaitClose()
            }

        override fun handleRemoteOffer(
            contact: Session,
            mediaRequest: MediaRequest,
            sessionDescription: Sdp,
        ): Flow<Pair<Session, Sdp>> {
            return callbackFlow {
                log.d("Setting up remote offer to peer connection")
                peerConnectionDataSource.handleRemoteOffer(
                    contact.getId(),
                    sessionDescription.toWebRtc(),
                    mediaRequest.toMediaConstraints(),
                ) {
                        answer ->
                    launch { send(Pair(contact, answer.toDomain())) }
                }
                awaitClose()
            }
        }

        override fun handleRemoteAnswer(
            contact: Session,
            sessionDescription: Sdp,
        ) {
            log.d("Setting up remote answer to peer connection")
            peerConnectionDataSource.handleRemoteAnswer(contact.getId(), sessionDescription.toWebRtc())
        }

        override fun getLocalRenderer(): ProxyVideoSink {
            return mediaSourceDataSource.proxyLocalVideoSink
        }

        override fun getRemoteRenderer(user: Session): ProxyVideoSink {
            return media.remoteSink(user.getId())
        }

        fun getRemoteVideoTrack(peerConnection: PeerConnection): VideoTrack {
            return peerConnection.transceivers.filter { it.mediaType == MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO }
                .first().receiver.track() as VideoTrack
        }
    }
