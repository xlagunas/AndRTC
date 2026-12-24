package cat.xlagunas.call

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
class CallDto(
    @SerialName("callId") val roomId: String,
)
