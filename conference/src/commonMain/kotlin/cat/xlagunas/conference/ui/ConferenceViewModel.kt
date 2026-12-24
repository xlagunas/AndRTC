package cat.xlagunas.conference.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cat.xlagunas.call.CallRepository
import cat.xlagunas.call.IceServerRepository
import cat.xlagunas.conference.domain.CallContact
import cat.xlagunas.conference.domain.CallPhase
import cat.xlagunas.conference.domain.CallTarget
import cat.xlagunas.conference.domain.ConferenceRepository
import cat.xlagunas.conference.domain.EndReason
import cat.xlagunas.conference.domain.LocalMediaControls
import cat.xlagunas.conference.domain.MediaRequest
import cat.xlagunas.conference.domain.PeerStatus
import cat.xlagunas.conference.video.ConferenceRenderers
import cat.xlagunas.core.call.RingingCall
import cat.xlagunas.core.scheduler.CoroutineDispatchers
import cat.xlagunas.signaling.domain.AnswerMessage
import cat.xlagunas.signaling.domain.IceCandidate
import cat.xlagunas.signaling.domain.IceCandidateMessage
import cat.xlagunas.signaling.domain.Session
import co.touchlab.kermit.Logger
import dev.zacsweers.metro.Inject
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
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
import kotlin.concurrent.Volatile
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val log = Logger.withTag("ConferenceViewModel")

@OptIn(ExperimentalAtomicApi::class)
@Inject
class ConferenceViewModel(
    private val conferenceRepository: ConferenceRepository,
    private val renderers: ConferenceRenderers,
    private val signaling: cat.xlagunas.signaling.Signaling,
    private val target: CallTarget,
    private val callRepository: CallRepository,
    private val iceServerRepository: IceServerRepository,
    private val dispatchers: CoroutineDispatchers,
    private val mediaControls: LocalMediaControls,
    private val clock: Clock,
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
    @Volatile
    private var callCreation: Job? = null

    /** Set once by the first transition to [CallPhase.Ended], which is terminal. */
    private val ended = AtomicBoolean(false)

    /**
     * Held while joining a room and while ending, so a room is never joined after the call ended,
     * and while a peer starts the call, so it is not ended as unanswered at the same time.
     */
    private val joinLock = SynchronizedObject()

    /** The room of the call once joined, to join it again after a reconnection. */
    @Volatile
    private var joinedRoom: String? = null

    /** Set by a reconnection until the room is joined again. */
    private val rejoinPending = AtomicBoolean(false)

    /** Listens to signaling for the whole call; cancelled when the call ends. */
    @Volatile
    private var signalingJob: Job? = null

    /** Every remote peer id seen in this call: only a call that ever had a single peer closes when it leaves. */
    private val seenPeers = mutableSetOf<String>()

    /** Guards [seenPeers] and [disconnectionTimeouts]: the peers report from several threads. */
    private val peersLock = SynchronizedObject()

    private val _elapsed = MutableStateFlow(Duration.ZERO)

    /** How long the call has been [CallPhase.InCall]: zero before, frozen once it ends. */
    val elapsed: StateFlow<Duration> = _elapsed.asStateFlow()

    /** Updates [elapsed] every second while in call. */
    @Volatile
    private var elapsedTicker: Job? = null

    /** Ends an outgoing call that nobody answers within [RingingCall.TIMEOUT]. */
    @Volatile
    private var ringTimeout: Job? = null

    private val _remoteParticipants = MutableStateFlow<List<RemoteParticipant>>(emptyList())

    /** The remote peers with a peer connection, in the order they joined. */
    val remoteParticipants: StateFlow<List<RemoteParticipant>> = _remoteParticipants.asStateFlow()

    /** How many remote peers are in the conference. */
    val conferenceAttendees: StateFlow<Int> =
        remoteParticipants.map { it.size }.stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    private val _localVideo = MutableStateFlow<LocalVideoState>(LocalVideoState.Idle)
    val localVideo: StateFlow<LocalVideoState> = _localVideo.asStateFlow()

    private val disconnectionTimeouts = mutableMapOf<String, Job>()

    private val iceCandidateChannel = Channel<Pair<Session, IceCandidate>>(0)

    fun onStart(userConstraints: MediaRequest) {
        // A call that already ended (hung up before the start) starts nothing.
        if (started || ended.load()) return
        started = true
        // Connected for as long as the call lasts, whatever happens to the screen.
        signaling.connect()
        conferenceRepository.startLocalMedia(userConstraints)
        signalingJob =
            viewModelScope.launch(dispatchers.io) {
                // Listen to remote candidates and send local ones from the start, once for every peer:
                // a peer trickles its candidates right after its offer or answer, and Socket.IO drops
                // the ones that arrive while nobody is listening.
                handleIncomingIceCandidateRequests()
                consumeIceCandidates()

                handleIncomingOfferRequests(userConstraints)

                handleIncomingAnswerRequests()

                handleIncomingUsers(userConstraints)

                handleReconnections()

                if (target is CallTarget.Incoming) {
                    loadIceServers()
                    joinRoomUnlessEnded(target.roomId)
                }
            }
        // The call may have ended while the signaling was starting.
        if (ended.load()) signalingJob?.cancel()
        if (target is CallTarget.Outgoing) {
            callCreation = viewModelScope.launch(dispatchers.io) { createCallAndJoin(target.contact) }
        }

        _localVideo.value = LocalVideoState.Ready(renderers.localVideo())
    }

    /**
     * Before joining the room, because the peers connect as soon as it is joined. A failure does not
     * stop the call: peers on the same network connect without servers.
     */
    private suspend fun loadIceServers() {
        try {
            conferenceRepository.useIceServers(iceServerRepository.getIceServers())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log.w("Could not load the ICE servers, calling without them", e)
        }
    }

    /** Creates the call with [contact] on the backend, then joins its room; any failure ends the call. */
    private suspend fun createCallAndJoin(contact: CallContact) {
        loadIceServers()
        val call =
            try {
                callRepository.createCall(listOf(contact.id))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.e("Could not create the call with ${contact.id}", e)
                endCall(EndReason.Failed)
                return
            }
        var ringing = false
        _state.update { current ->
            ringing = current.phase == CallPhase.Creating && !ended.load()
            if (ringing) current.copy(phase = CallPhase.Ringing) else current
        }
        // Hung up while the call was being created: the room must not be joined.
        if (ringing) {
            joinRoomUnlessEnded(call.id)
            // Only once the room is joined, so the timeout can never end the call before it is.
            startRingTimeout()
        }
    }

    private fun startRingTimeout() {
        ringTimeout =
            viewModelScope.launch(dispatchers.default) {
                delay(RingingCall.TIMEOUT)
                endCall(EndReason.NoAnswer) { _state.value.phase == CallPhase.Ringing }
            }
        // The call may have ended while the timeout was starting.
        if (ended.load()) ringTimeout?.cancel()
    }

    /**
     * Joins [roomId] unless the call ended. Under [joinLock], as [endCall] marks the end: either the
     * room is joined before the end (and [endCall] leaves it afterwards) or it is not joined at all.
     */
    private fun joinRoomUnlessEnded(roomId: String) {
        synchronized(joinLock) {
            if (ended.load()) return
            joinedRoom = roomId
            conferenceRepository.joinRoom(roomId)
        }
    }

    /** Mutes or unmutes the local microphone; local only, the peers keep the track. */
    fun toggleMicrophone() {
        val enabled = updateUnlessEnded { it.copy(micOn = !it.micOn) }?.micOn ?: return
        mediaControls.setMicrophoneEnabled(enabled)
    }

    /** Turns the local camera off or on; local only, the peers keep the track. */
    fun toggleCamera() {
        val enabled = updateUnlessEnded { it.copy(cameraOn = !it.cameraOn) }?.cameraOn ?: return
        mediaControls.setCameraEnabled(enabled)
    }

    /** Switches between the front and back cameras. */
    fun flipCamera() {
        if (ended.load()) return
        mediaControls.switchCamera()
    }

    /** Shows or hides the call controls. */
    fun toggleControls() {
        _state.update { it.copy(controlsVisible = !it.controlsVisible) }
    }

    /** Stops creating the call, leaves the room and ends the call; hanging up again does nothing. */
    fun hangUp() {
        endCall(EndReason.HungUp)
    }

    /** Applies [transform] unless the call ended; returns the new state, or null when it ended. */
    private inline fun updateUnlessEnded(transform: (CallUiState) -> CallUiState): CallUiState? {
        while (true) {
            val current = _state.value
            if (ended.load()) return null
            val next = transform(current)
            if (_state.compareAndSet(current, next)) return next
        }
    }

    /**
     * The single way into [CallPhase.Ended]: the first call for which [onlyIf] holds wins. It stops
     * the call creation, the ringing timeout, the elapsed time and the signaling listeners, and leaves the room (closes the peers and releases the local media) before the
     * screen sees the end.
     */
    private fun endCall(
        reason: EndReason,
        onlyIf: () -> Boolean = { true },
    ) {
        synchronized(joinLock) {
            if (!onlyIf() || !ended.compareAndSet(expectedValue = false, newValue = true)) return
        }
        log.d("Ending the call: $reason")
        callCreation?.cancel()
        ringTimeout?.cancel()
        elapsedTicker?.cancel()
        // No peer connection is created or answered once the call ended and the media is released.
        signalingJob?.cancel()
        conferenceRepository.logoutRoom()
        signaling.disconnect()
        _state.update { it.copy(phase = CallPhase.Ended(reason)) }
    }

    /** The first remote peer starts the call. */
    private fun onPeerJoined(peerId: String) {
        synchronized(peersLock) { seenPeers += peerId }
        val now = clock.now()
        var started = false
        synchronized(joinLock) {
            _state.update { current ->
                started = (current.phase == CallPhase.Ringing || current.phase == CallPhase.Creating) && !ended.load()
                if (started) current.copy(phase = CallPhase.InCall(now)) else current
            }
        }
        ringTimeout?.cancel()
        if (started) startElapsedTicker(now)
    }

    private fun startElapsedTicker(startedAt: Instant) {
        elapsedTicker =
            viewModelScope.launch(dispatchers.default) {
                while (true) {
                    _elapsed.value = clock.now() - startedAt
                    delay(1.seconds)
                }
            }
        // The call may have ended while the ticker was starting.
        if (ended.load()) elapsedTicker?.cancel()
    }

    /** A 1:1 call ends when its only peer leaves; a multi-party call stays open even when empty. */
    private fun onPeerRemoved(remaining: List<RemoteParticipant>) {
        val seen = synchronized(peersLock) { seenPeers.size }
        if (remaining.isEmpty() && seen == 1) endCall(EndReason.PeerLeft)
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

    private fun CoroutineScope.handleReconnections() {
        signaling.onReconnected()
            .onEach {
                rejoinPending.store(true)
                rejoinWhenAlone()
            }
            .launchIn(this)
    }

    /**
     * Joins the room again after a lost connection, but only with nobody in the call: the media goes
     * directly between the peers and can survive it, and they would see this client as another
     * participant, because the server gives it a new id. When the peers were lost too, it joins once the
     * last one is removed.
     */
    private fun rejoinWhenAlone() {
        val room = joinedRoom ?: return
        if (_remoteParticipants.value.isEmpty() && rejoinPending.compareAndSet(expectedValue = true, newValue = false)) {
            joinRoomUnlessEnded(room)
        }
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
        val participant = RemoteParticipant(session.getId(), renderers.remoteVideo(session))
        _remoteParticipants.update { participants ->
            participants.filterNot { it.sessionId == session.getId() } + participant
        }
        onPeerJoined(session.getId())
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
            PeerStatus.CONNECTED -> cancelDisconnectionTimeout(session)
            PeerStatus.DISCONNECTED ->
                synchronized(peersLock) {
                    disconnectionTimeouts.getOrPut(session.getId()) {
                        launch {
                            delay(PEER_DISCONNECTION_TIMEOUT_MS)
                            log.d("Peer ${session.getId()} did not reconnect, removing it")
                            removePeer(session)
                        }
                    }
                }
            PeerStatus.FAILED, PeerStatus.CLOSED -> removePeer(session)
        }
    }

    private fun cancelDisconnectionTimeout(session: Session) {
        synchronized(peersLock) { disconnectionTimeouts.remove(session.getId()) }?.cancel()
    }

    private fun removePeer(session: Session) {
        cancelDisconnectionTimeout(session)
        var removed = false
        var remaining = emptyList<RemoteParticipant>()
        _remoteParticipants.update { participants ->
            remaining = participants.filterNot { it.sessionId == session.getId() }
            removed = remaining.size != participants.size
            remaining
        }
        if (removed) {
            conferenceRepository.removePeer(session)
            onPeerRemoved(remaining)
            rejoinWhenAlone()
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
        signaling.disconnect()
    }

    companion object {
        /** How long a disconnected peer has to reconnect before its video is removed. */
        const val PEER_DISCONNECTION_TIMEOUT_MS = 5_000L
    }
}
