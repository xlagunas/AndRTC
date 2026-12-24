package cat.xlagunas.push

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PushTokenDto(
    @SerialName("value") val value: String,
    @SerialName("platform") val platform: String = "ANDROID",
)
