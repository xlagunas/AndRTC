package cat.xlagunas.contact.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class FriendDto(
    val id: Long,
    val username: String,
    val name: String,
    val email: String,
    val profilePic: String? = null,
    @SerialName("status") val relationship: Relationship,
)

@Serializable
enum class Relationship { NONE, REQUESTED, PENDING, ACCEPTED }
