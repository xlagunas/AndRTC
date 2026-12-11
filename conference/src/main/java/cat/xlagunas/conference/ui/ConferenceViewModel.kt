package cat.xlagunas.conference.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cat.xlagunas.call.CallRepository
import cat.xlagunas.conference.data.ConferenceRenderers
import cat.xlagunas.conference.domain.CallContact
import cat.xlagunas.conference.domain.CallPhase
import cat.xlagunas.conference.domain.CallTarget
import cat.xlagunas.conference.domain.ConferenceRepository
import cat.xlagunas.conference.domain.EndReason
import cat.xlagunas.conference.domain.MediaRequest
import cat.xlagunas.conference.domain.PeerStatus
import cat.xlagunas.core.scheduler.CoroutineDispatchers
import cat.xlagunas.signaling.domain.AnswerMessage
import cat.xlagunas.signaling.domain.IceCandidate
import cat.xlagunas.signaling.domain.IceCandidateMessage
import cat.xlagunas.signaling.domain.Session
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.webrtc.EglBase
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

private val log = Logger.withTag("ConferenceViewModel")

class ConferenceViewModel
    @Inject
    constructor(
        private val conferenceRepository: ConferenceRepository,
        private val renderers: ConferenceRenderers,
        private val eglContext: EglBase.Context,
        private val signaling: cat.xlagunas.signaling.Signaling,
        private val target: CallTarget,
        private val callRepository: CallRepository,
        private val dispatchers: CoroutineDispatchers,
    ) : ViewModel() {
        private val _state =
            MutableStateFlow(
                when (target) {
                    is CallTarget.Outgoing -> CallUiState(phase = CallPhase.Creating, contact = target.contact)
                    is CallTarget.Incoming -> CallUiState(phase = CallPhase.Ringing, contact = null)
                },
            )

        /** The call screen: the call's phase, who is called and the local controls. */
        val state: StateFlow<CallUiState> = _state.asStateFlow()

        /** Set by the first [onStart]: the permissions result or a recreation must not start the call twice. */
        private var started = false

        /** Creates the outgoing call and joins its room; kept to stop it when the user hangs up. */
        private var callCreation: Job? = null

        private val _remoteParticipants = MutableStateFlow<List<RemoteParticipant>>(emptyList())

        /** The remote peers with a peer connection, in the order they joined. */
        val remoteParticipants: StateFlow<List<RemoteParticipant>> = _remoteParticipants.asStateFlow()

        /** How many remote peers are in the conference. */
        val conferenceAttendees: StateFlow<Int> =
            remoteParticipants.map { it.size }.stateIn(viewModelScope, SharingStarted.Eagerly, 0)

        private val _localVideo = MutableStateFlow<LocalVideoState>(LocalVideoState.Idle)
        val localVideo: StateFlow<LocalVideoState> = _localVideo.asStateFlow()

        private val _requestedMedia = MutableStateFlow<MediaRequestState>(MediaRequestState.None)
        val requestedMedia: StateFlow<MediaRequestState> = _requestedMedia.asStateFlow()

        fun requestMedia(request: MediaRequest) {
            _requestedMedia.value = MediaRequestState.Requested(request)
        }

        /** The screen handled the requested media: returning to it must not handle it again. */
        fun onMediaRequestHandled() {
            _requestedMedia.value = MediaRequestState.None
        }

        fun getEGLContext(): EglBase.Context {
            return eglContext
        }

        private val disconnectionTimeouts = ConcurrentHashMap<String, Job>()

        private val iceCandidateChannel = Channel<Pair<Session, IceCandidate>>(0)

        fun onStart(userConstraints: MediaRequest) {
            if (started) return
            started = true
            conferenceRepository.startLocalMedia(userConstraints)
            viewModelScope.launch(dispatchers.io) {
                // Listen to remote candidates and send local ones from the start, once for every peer:
                // a peer trickles its candidates right after its offer or answer, and Socket.IO drops
                // the ones that arrive while nobody is listening.
                handleIncomingIceCandidateRequests()
                consumeIceCandidates()

                handleIncomingOfferRequests(userConstraints)

                handleIncomingAnswerRequests()

                handleIncomingUsers(userConstraints)

                if (target is CallTarget.Incoming) conferenceRepository.joinRoom(target.roomId)
            }
            if (target is CallTarget.Outgoing) {
                callCreation = viewModelScope.launch(dispatchers.io) { createCallAndJoin(target.contact) }
            }

            _localVideo.value = LocalVideoState.Ready(renderers.getLocalRenderer())
        }

        /** Creates the call with [contact] on the backend, then joins its room; any failure ends the call. */
        private suspend fun createCallAndJoin(contact: CallContact) {
            val call =
                try {
                    callRepository.createCall(listOf(contact.id))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    log.e("Could not create the call with ${contact.id}", e)
                    _state.update { it.copy(phase = CallPhase.Ended(EndReason.Failed)) }
                    return
                }
            _state.update { it.copy(phase = CallPhase.Ringing) }
            conferenceRepository.joinRoom(call.id)
        }

        private fun CoroutineScope.handleIncomingUsers(userConstraints: MediaRequest) {
            conferenceRepository.onNewUser()
                .onEach { session -> createPeerConnection(session) }
                .flatMapMerge { conferenceRepository.createOffer(it, userConstraints) }
                .onEach {
                    signaling.sendOffer(
                        cat.xlagunas.signaling.domain.OfferMessage(
                            it.first,
                            it.second,
                        ),
                    )
                }
                .catch { log.e("", it) }
                .launchIn(this)
        }

        private fun CoroutineScope.handleIncomingAnswerRequests() {
            signaling.onReceiveAnswer()
                .onEach { conferenceRepository.handleRemoteAnswer(it.receiver, it.answer) }
                .launchIn(this)
        }

        private fun CoroutineScope.handleIncomingIceCandidateRequests() {
            signaling.onReceiveIceCandidate()
                .onEach {
                    conferenceRepository.addIceCandidate(it.receiver, it.iceCandidate)
                }.launchIn(this)
        }

        private fun CoroutineScope.handleIncomingOfferRequests(userConstraints: MediaRequest) {
            signaling.onReceiveOffer()
                .onEach { offer -> createPeerConnection(offer.receiver) }
                .flatMapMerge {
                    conferenceRepository.handleRemoteOffer(
                        it.receiver,
                        userConstraints,
                        it.offer,
                    )
                }
                .onEach {
                    signaling.sendAnswer(
                        AnswerMessage(
                            it.first,
                            it.second,
                        ),
                    )
                }
                .launchIn(this)
        }

        private fun CoroutineScope.createPeerConnection(session: Session) {
            val created =
                conferenceRepository.createPeerConnection(
                    session,
                    onIceCandidateGenerated = { launch { iceCandidateChannel.send(it) } },
                    // Arrives on the WebRTC signaling thread, where closing a peer connection deadlocks.
                    onStatusChanged = { status -> launch { onPeerStatusChanged(session, status) } },
                )
            if (created) addParticipant(session)
        }

        private fun addParticipant(session: Session) {
            val participant = RemoteParticipant(session.getId(), renderers.getRemoteRenderer(session))
            _remoteParticipants.update { participants ->
                participants.filterNot { it.sessionId == session.getId() } + participant
            }
        }

        /**
         * The signaling server does not announce that a peer left, so its peer connection tells:
         * failed or closed removes it at once, disconnected removes it unless it reconnects within
         * [PEER_DISCONNECTION_TIMEOUT_MS].
         */
        private fun CoroutineScope.onPeerStatusChanged(
            session: Session,
            status: PeerStatus,
        ) {
            when (status) {
                PeerStatus.CONNECTED -> disconnectionTimeouts.remove(session.getId())?.cancel()
                PeerStatus.DISCONNECTED ->
                    disconnectionTimeouts.computeIfAbsent(session.getId()) {
                        launch {
                            delay(PEER_DISCONNECTION_TIMEOUT_MS)
                            log.d("Peer ${session.getId()} did not reconnect, removing it")
                            removePeer(session)
                        }
                    }
                PeerStatus.FAILED, PeerStatus.CLOSED -> removePeer(session)
            }
        }

        private fun removePeer(session: Session) {
            disconnectionTimeouts.remove(session.getId())?.cancel()
            var removed = false
            _remoteParticipants.update { participants ->
                val remaining = participants.filterNot { it.sessionId == session.getId() }
                removed = remaining.size != participants.size
                remaining
            }
            if (removed) {
                conferenceRepository.removePeer(session)
            }
        }

        private fun CoroutineScope.consumeIceCandidates() {
            launch {
                iceCandidateChannel.consumeEach {
                    signaling.sendIceCandidate(
                        IceCandidateMessage(
                            it.first,
                            it.second,
                        ),
                    )
                }
            }
        }

        override fun onCleared() {
            conferenceRepository.logoutRoom()
        }

        companion object {
            /** How long a disconnected peer has to reconnect before its video is removed. */
            const val PEER_DISCONNECTION_TIMEOUT_MS = 5_000L
        }
    }
