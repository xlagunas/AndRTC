package cat.xlagunas.user

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UserDto(
    @SerialName("id") val id: Long? = null,
    @SerialName("username") val username: String,
    @SerialName("firstname") val firstName: String,
    @SerialName("lastname") val lastName: String,
    @SerialName("email") val email: String,
    @SerialName("profilePic") val profilePic: String? = null,
    @SerialName("password") val password: String? = null,
)
