package cat.xlagunas.user.auth

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AuthDto(
    @SerialName("username") val username: String,
    @SerialName("password") val password: String,
)
