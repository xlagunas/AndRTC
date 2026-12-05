package cat.xlagunas.conference.data

import cat.xlagunas.conference.data.MediaDataSourceImp.Companion.VIDEO_TRACK_ID
import cat.xlagunas.conference.domain.ConferenceMedia
import cat.xlagunas.conference.domain.ConferenceRepository
import cat.xlagunas.conference.domain.MediaRequest
import cat.xlagunas.conference.domain.PeerStatus
import cat.xlagunas.core.di.Feature
import cat.xlagunas.signaling.SocketIOSignaling
import cat.xlagunas.signaling.domain.IceCandidate
import cat.xlagunas.signaling.domain.Sdp
import cat.xlagunas.signaling.domain.Session
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import org.webrtc.MediaStreamTrack
import org.webrtc.PeerConnection
import org.webrtc.VideoTrack
import timber.log.Timber
import javax.inject.Inject

@Feature
class ConferenceRepositoryImp
    @Inject
    constructor(
        private val peerConnectionDataSource: PeerConnectionDataSource,
        private val mediaSourceDataSource: MediaDataSourceImp,
        private val signaling: SocketIOSignaling,
    ) : ConferenceRepository, ConferenceRenderers {
        private val media =
            ConferenceMedia(
                openLocalVideo = { mediaSourceDataSource.openCameraVideo() },
                newRemoteSink = ::ProxyVideoSink,
            )

        override fun joinRoom(roomId: String) {
            signaling.joinConference(roomId)
        }

        override fun onNewUser(): Flow<Session> {
            return signaling.onNewSession()
        }

        override suspend fun registerUser() {
        }

        override fun logoutRoom() {
            Timber.d("Logging out room!")
            peerConnectionDataSource.removeAllPeerConnections()
            media.release()
        }

        override fun addIceCandidate(
            contact: Session,
            iceCandidate: IceCandidate,
        ) {
            Timber.d("Adding Ice candidate for ${contact.getId()}")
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
                Timber.w("PeerConnection was not correctly instantiated, returned null on creation")
                return false
            }
            media.localVideo()?.let { peer.addTrack(it.track, listOf(VIDEO_TRACK_ID)) }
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
                Timber.d("Setting up remote offer to peer connection")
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
            Timber.d("Setting up remote answer to peer connection")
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
