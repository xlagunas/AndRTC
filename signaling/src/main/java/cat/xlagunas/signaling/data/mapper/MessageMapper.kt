package cat.xlagunas.signaling.data.mapper

import cat.xlagunas.signaling.data.AnswerMessageDto
import cat.xlagunas.signaling.data.IceCandidateMessageDto
import cat.xlagunas.signaling.data.MessageDto
import cat.xlagunas.signaling.data.OfferMessageDto
import cat.xlagunas.signaling.data.toDomain
import cat.xlagunas.signaling.data.toDto
import cat.xlagunas.signaling.domain.AnswerMessage
import cat.xlagunas.signaling.domain.IceCandidateMessage
import cat.xlagunas.signaling.domain.Message
import cat.xlagunas.signaling.domain.MessageType
import cat.xlagunas.signaling.domain.OfferMessage
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject

class MessageMapper
    @Inject
    constructor(private val json: Json) {
        private fun convertMessage(messageDto: MessageDto): Message {
            return when (messageDto.type) {
                MessageType.OFFER -> json.decodeFromString<OfferMessageDto>(messageDto.data).toDomain()
                MessageType.ANSWER -> json.decodeFromString<AnswerMessageDto>(messageDto.data).toDomain()
                MessageType.ICE_CANDIDATE -> json.decodeFromString<IceCandidateMessageDto>(messageDto.data).toDomain()
            }
        }

        fun serializeMessage(message: Message): String {
            return when (message) {
                is OfferMessage -> json.encodeToString(message.toDto())
                is AnswerMessage -> json.encodeToString(message.toDto())
                is IceCandidateMessage -> json.encodeToString(message.toDto())
            }
        }

        fun convertMessageDto(serializedMessage: String): Message {
            val messageDto = json.decodeFromString<MessageDto>(serializedMessage)
            return convertMessage(messageDto)
        }

        fun serializeMessageDto(messageDto: MessageDto): String = json.encodeToString(messageDto)
    }
