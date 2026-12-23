package cat.xlagunas.signaling

import cat.xlagunas.signaling.domain.AnswerMessage
import cat.xlagunas.signaling.domain.IceCandidateMessage
import cat.xlagunas.signaling.domain.OfferMessage
import cat.xlagunas.signaling.domain.Session
import kotlinx.coroutines.flow.Flow

interface Signaling {
    /** Starts connecting to the signaling server. */
    fun connect()

    /** Leaves the room and closes the connection for good. */
    fun disconnect()

    /**
     * Emits when a lost connection is back with a new id. The server no longer has this client in the
     * room, and joining it again makes every peer in it see a new user.
     */
    fun onReconnected(): Flow<Unit>

    /** Joins the room now, or once connected. */
    fun joinConference(conferenceId: String)

    fun onNewSession(): Flow<Session>

    fun sendOffer(offer: OfferMessage)

    fun sendAnswer(answer: AnswerMessage)

    fun sendIceCandidate(iceCandidate: IceCandidateMessage)

    fun onReceiveOffer(): Flow<OfferMessage>

    fun onReceiveAnswer(): Flow<AnswerMessage>

    fun onReceiveIceCandidate(): Flow<IceCandidateMessage>
}
