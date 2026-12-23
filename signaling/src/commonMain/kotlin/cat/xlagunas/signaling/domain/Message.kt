package cat.xlagunas.signaling.domain

sealed class Message {
    abstract val receiver: Session
}

data class OfferMessage(
    override val receiver: Session,
    val offer: Sdp,
) : Message()

data class AnswerMessage(
    override val receiver: Session,
    val answer: Sdp,
) : Message()

data class IceCandidateMessage(
    override val receiver: Session,
    val iceCandidate: IceCandidate,
) : Message()
