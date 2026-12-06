package cat.xlagunas.signaling.data

import cat.xlagunas.signaling.domain.AnswerMessage
import cat.xlagunas.signaling.domain.IceCandidate
import cat.xlagunas.signaling.domain.IceCandidateMessage
import cat.xlagunas.signaling.domain.OfferMessage
import cat.xlagunas.signaling.domain.Sdp
import cat.xlagunas.signaling.domain.SdpType
import kotlinx.serialization.Serializable

@Serializable
data class SessionDto(val id: String)

@Serializable
enum class SdpTypeDto { OFFER, PRANSWER, ANSWER, ROLLBACK }

@Serializable
data class SdpDto(val type: SdpTypeDto, val description: String)

@Serializable
data class IceCandidateDto(
    val sdpMid: String? = null,
    val sdpMLineIndex: Int = 0,
    val sdp: String,
)

@Serializable
data class OfferMessageDto(val receiver: SessionDto, val offer: SdpDto)

@Serializable
data class AnswerMessageDto(val receiver: SessionDto, val answer: SdpDto)

@Serializable
data class IceCandidateMessageDto(val receiver: SessionDto, val iceCandidate: IceCandidateDto)

private fun cat.xlagunas.signaling.domain.Session.toDto() = SessionDto(getId())

private fun Sdp.toDto() = SdpDto(SdpTypeDto.valueOf(type.name), description)

private fun SdpDto.toDomain() = Sdp(SdpType.valueOf(type.name), description)

private fun IceCandidate.toDto() = IceCandidateDto(sdpMid, sdpMLineIndex, sdp)

private fun IceCandidateDto.toDomain() = IceCandidate(sdpMid, sdpMLineIndex, sdp)

fun OfferMessage.toDto() = OfferMessageDto(receiver.toDto(), offer.toDto())

fun AnswerMessage.toDto() = AnswerMessageDto(receiver.toDto(), answer.toDto())

fun IceCandidateMessage.toDto() = IceCandidateMessageDto(receiver.toDto(), iceCandidate.toDto())

fun OfferMessageDto.toDomain() = OfferMessage(UserSession(receiver.id), offer.toDomain())

fun AnswerMessageDto.toDomain() = AnswerMessage(UserSession(receiver.id), answer.toDomain())

fun IceCandidateMessageDto.toDomain() = IceCandidateMessage(UserSession(receiver.id), iceCandidate.toDomain())
