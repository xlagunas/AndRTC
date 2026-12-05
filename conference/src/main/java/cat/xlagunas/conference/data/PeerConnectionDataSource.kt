package cat.xlagunas.conference.data

import cat.xlagunas.conference.domain.PeerStatus
import cat.xlagunas.conference.domain.PendingIceCandidates
import cat.xlagunas.signaling.domain.Session
import co.touchlab.kermit.Logger
import org.webrtc.IceCandidate
import org.webrtc.Logging
import org.webrtc.MediaConstraints
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.SessionDescription
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

private val log = Logger.withTag("PeerConnectionDataSource")

class PeerConnectionDataSource
    @Inject
    constructor(
        private val peerConnectionFactory: PeerConnectionFactory,
        private val rtcConfiguration: PeerConnection.RTCConfiguration,
    ) {
        private val peerConnectionMap = ConcurrentHashMap<String, PeerConnection>()
        private val pendingIceCandidates = PendingIceCandidates<IceCandidate>()

        fun getPeerConnection(userId: String): PeerConnection? {
            return peerConnectionMap[userId]
        }

        fun addIceCandidate(
            userId: String,
            iceCandidate: IceCandidate,
        ) {
            if (pendingIceCandidates.add(userId, iceCandidate)) {
                getPeerConnection(userId)?.addIceCandidate(iceCandidate)
            } else {
                log.d("Queuing ICE candidate for $userId until its remote description is set")
            }
        }

        private fun applyQueuedIceCandidates(userId: String) {
            val queued = pendingIceCandidates.markReady(userId)
            log.d("Remote description set for $userId, applying ${queued.size} queued ICE candidates")
            val peerConnection = getPeerConnection(userId)
            queued.forEach { peerConnection?.addIceCandidate(it) }
        }

        private fun addPeerConnection(
            userId: String,
            peerConnection: PeerConnection,
        ) {
            peerConnectionMap[userId] = peerConnection
        }

        fun createPeerConnection(
            user: Session,
            onIceCandidate: (iceCandidate: Pair<Session, IceCandidate>) -> Unit,
            onStatusChanged: (PeerStatus) -> Unit,
        ): PeerConnection? {
            log.d("Creating peer connection per ${user.getId()}")
            val peerObserver = VivPeerConnectionObserver(user, onIceCandidate, onStatusChanged)
            return peerConnectionFactory.createPeerConnection(rtcConfiguration, peerObserver)?.apply {
                Logging.enableLogToDebugOutput(Logging.Severity.LS_INFO)
                addPeerConnection(user.getId(), this)
            }
        }

        /**
         * Closes and forgets [userId]'s peer connection and its queued ICE candidates. Must not run on
         * the WebRTC signaling thread (where observer callbacks arrive): disposing there deadlocks.
         */
        fun removePeerConnection(userId: String) {
            log.d("Removing peer connection of $userId")
            pendingIceCandidates.remove(userId)
            peerConnectionMap.remove(userId)?.dispose()
        }

        /** Closes every peer connection. */
        fun removeAllPeerConnections() {
            peerConnectionMap.keys.toList().forEach(::removePeerConnection)
        }

        fun createOffer(
            userId: String,
            peerConnectionConstraints: MediaConstraints,
            block: (sessionDescription: SessionDescription) -> Unit,
        ) {
            log.d("Creating offer for $userId")
            val sdpObserver =
                object : VivSdpObserver(userId) {
                    override fun onCreateSuccess(sessionDescription: SessionDescription) {
                        super.onCreateSuccess(sessionDescription)
                        getPeerConnection(userId)?.setLocalDescription(this, sessionDescription)
                        block(sessionDescription)
                    }
                }
            getPeerConnection(userId)?.createOffer(sdpObserver, peerConnectionConstraints)
        }

        fun handleRemoteAnswer(
            contactId: String,
            sessionDescription: SessionDescription,
        ) {
            log.d("Handling remote answer for $contactId")
            val peerConnection = getPeerConnection(contactId)
            peerConnection?.setRemoteDescription(RemoteDescriptionObserver(contactId), sessionDescription)
        }

        fun handleRemoteOffer(
            contactId: String,
            sessionDescription: SessionDescription,
            constraints: MediaConstraints,
            block: (sessionDescription: SessionDescription) -> Unit,
        ) {
            log.d("Handling remote offer from $contactId")
            val peerConnection = getPeerConnection(contactId)
            peerConnection?.setRemoteDescription(RemoteDescriptionObserver(contactId), sessionDescription)

            val sdpObserver =
                object : VivSdpObserver(contactId) {
                    override fun onCreateSuccess(sessionDescription: SessionDescription) {
                        log.d("Sending answer message to $contactId")
                        peerConnection?.setLocalDescription(this, sessionDescription)
                        block(sessionDescription)
                    }
                }
            peerConnection?.createAnswer(sdpObserver, constraints)
        }

        private inner class RemoteDescriptionObserver(
            private val contactId: String,
        ) : VivSdpObserver(contactId) {
            override fun onSetSuccess() {
                super.onSetSuccess()
                applyQueuedIceCandidates(contactId)
            }
        }
    }
