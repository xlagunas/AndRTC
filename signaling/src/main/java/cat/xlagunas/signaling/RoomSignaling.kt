package cat.xlagunas.signaling

import cat.xlagunas.signaling.data.MessageDto
import cat.xlagunas.signaling.data.UserSession
import cat.xlagunas.signaling.data.mapper.MessageMapper
import cat.xlagunas.signaling.data.mapper.SessionMapper
import cat.xlagunas.signaling.domain.AnswerMessage
import cat.xlagunas.signaling.domain.IceCandidateMessage
import cat.xlagunas.signaling.domain.Message
import cat.xlagunas.signaling.domain.MessageType
import cat.xlagunas.signaling.domain.OfferMessage
import cat.xlagunas.signaling.domain.Session
import co.touchlab.kermit.Logger
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map

private val log = Logger.withTag("RoomSignaling")

/** The signaling protocol (rooms and direct messages) over a [SignalingConnection]. */
@Inject
class RoomSignaling(
    private val messageMapper: MessageMapper,
    private val sessionMapper: SessionMapper,
    private val connection: SignalingConnection,
) : Signaling {
    /** A room to join as soon as it connects. */
    private val pendingRoom = MutableStateFlow<String?>(null)

    /** The socket id the room was joined with: the one the peers know this client by. */
    private val joinedId = MutableStateFlow<String?>(null)

    private val reconnections =
        MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    init {
        connection.onConnected {
            val lastJoinedId = joinedId.value
            if (!joinPendingRoom() && lastJoinedId != null && lastJoinedId != connection.id) {
                reconnections.tryEmit(Unit)
            }
        }
    }

    override fun connect() = connection.connect()

    override fun disconnect() {
        pendingRoom.value = null
        joinedId.value = null
        connection.disconnect()
    }

    override fun onReconnected(): Flow<Unit> = reconnections.asSharedFlow()

    override fun joinConference(conferenceId: String) {
        pendingRoom.value = conferenceId
        joinPendingRoom()
    }

    /** Joins the pending room if there is one and the socket is connected; called from both events, joins once. */
    private fun joinPendingRoom(): Boolean {
        val id = connection.id ?: return false
        val room = pendingRoom.getAndUpdate { null } ?: return false
        joinedId.value = id
        connection.emit(JOIN_ROOM, room)
        return true
    }

    override fun onNewSession(): Flow<Session> = events(NEW_USER).map { sessionMapper.convertSession(it) }

    override fun sendOffer(offer: OfferMessage) = send(offer.receiver, MessageType.OFFER) { offer.copy(receiver = it) }

    override fun sendAnswer(answer: AnswerMessage) = send(answer.receiver, MessageType.ANSWER) { answer.copy(receiver = it) }

    override fun sendIceCandidate(iceCandidate: IceCandidateMessage) =
        send(iceCandidate.receiver, MessageType.ICE_CANDIDATE) { iceCandidate.copy(receiver = it) }

    override fun onReceiveOffer(): Flow<OfferMessage> = directMessages().filterIsInstance()

    override fun onReceiveAnswer(): Flow<AnswerMessage> = directMessages().filterIsInstance()

    override fun onReceiveIceCandidate(): Flow<IceCandidateMessage> = directMessages().filterIsInstance()

    /** On the wire, the `receiver` of a payload is its sender: whom the other side has to answer. */
    private fun send(
        to: Session,
        type: MessageType,
        messageFrom: (Session) -> Message,
    ) {
        val localId = joinedId.value ?: connection.id
        if (localId == null) {
            log.w("Not connected, dropping $type")
            return
        }
        log.d("Sending $type")
        val data = messageMapper.serializeMessage(messageFrom(UserSession(localId)))
        connection.emit(DIRECT_MESSAGE, messageMapper.serializeMessageDto(MessageDto(localId, to.getId(), type, data)))
    }

    private fun directMessages(): Flow<Message> = events(DIRECT_MESSAGE).map { messageMapper.convertMessageDto(it) }

    private fun events(event: String): Flow<String> =
        callbackFlow {
            val subscription = connection.on(event) { trySend(it) }
            awaitClose { subscription.cancel() }
        }

    private companion object {
        const val JOIN_ROOM = "JOIN_ROOM"
        const val NEW_USER = "NEW_USER"
        const val DIRECT_MESSAGE = "DIRECT_MESSAGE"
    }
}
