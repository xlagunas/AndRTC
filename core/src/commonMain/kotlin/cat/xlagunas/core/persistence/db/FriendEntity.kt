package cat.xlagunas.core.persistence.db

data class FriendEntity(
    val friendId: Long,
    val userId: Long,
    val username: String,
    val name: String,
    val email: String,
    val imageUrl: String,
    val relationShipStatus: String,
)
