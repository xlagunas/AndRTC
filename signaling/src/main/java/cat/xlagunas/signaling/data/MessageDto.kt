package cat.xlagunas.signaling.data

import cat.xlagunas.signaling.domain.MessageType
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable
data class MessageDto(
    @SerialName("from")
    val localId: String,
    @SerialName("to")
    val destinationId: String,
    @SerialName("type")
    @Serializable(with = MessageTypeSerializer::class)
    val type: MessageType,
    @SerialName("data")
    val data: String,
)

internal object MessageTypeSerializer : KSerializer<MessageType> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("MessageType", PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: MessageType,
    ) = encoder.encodeString(value.name)

    override fun deserialize(decoder: Decoder): MessageType = MessageType.valueOf(decoder.decodeString())
}
