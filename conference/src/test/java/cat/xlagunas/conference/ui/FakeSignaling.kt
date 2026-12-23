package cat.xlagunas.conference.ui

import cat.xlagunas.signaling.Signaling
import cat.xlagunas.signaling.domain.AnswerMessage
import cat.xlagunas.signaling.domain.IceCandidateMessage
import cat.xlagunas.signaling.domain.OfferMessage
import cat.xlagunas.signaling.domain.Session
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Signaling fake that behaves like the Socket.IO client: an incoming event reaches only the
 * listeners registered when it arrives, and is lost when nobody is listening.
 */
class FakeSignaling : Signaling {
    val newSession = SocketEvent<Session>()
    val offers = SocketEvent<OfferMessage>()
    val answers = SocketEvent<AnswerMessage>()
    val iceCandidates = SocketEvent<IceCandidateMessage>()

    val reconnections = SocketEvent<Unit>()

    /** Every connect and disconnect, in order. */
    val connectionEvents = CopyOnWriteArrayList<String>()

    val joinedRooms = CopyOnWriteArrayList<String>()
    val sentOffers = CopyOnWriteArrayList<OfferMessage>()
    val sentAnswers = CopyOnWriteArrayList<AnswerMessage>()
    val sentIceCandidates = CopyOnWriteArrayList<IceCandidateMessage>()

    override fun connect() {
        connectionEvents += "connect"
    }

    override fun disconnect() {
        connectionEvents += "disconnect"
    }

    override fun onReconnected(): Flow<Unit> = reconnections.flow()

    override fun joinConference(conferenceId: String) {
        joinedRooms += conferenceId
    }

    override fun onNewSession(): Flow<Session> = newSession.flow()

    override fun sendOffer(offer: OfferMessage) {
        sentOffers += offer
    }

    override fun sendAnswer(answer: AnswerMessage) {
        sentAnswers += answer
    }

    override fun sendIceCandidate(iceCandidate: IceCandidateMessage) {
        sentIceCandidates += iceCandidate
    }

    override fun onReceiveOffer(): Flow<OfferMessage> = offers.flow()

    override fun onReceiveAnswer(): Flow<AnswerMessage> = answers.flow()

    override fun onReceiveIceCandidate(): Flow<IceCandidateMessage> = iceCandidates.flow()

    class SocketEvent<T> {
        private val listeners = CopyOnWriteArrayList<(T) -> Unit>()

        fun flow(): Flow<T> =
            callbackFlow {
                val listener: (T) -> Unit = { trySend(it) }
                listeners += listener
                awaitClose { listeners -= listener }
            }

        fun receive(value: T) {
            listeners.forEach { it(value) }
        }
    }
}
