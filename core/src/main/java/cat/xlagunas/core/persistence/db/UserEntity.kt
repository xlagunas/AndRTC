package cat.xlagunas.core.persistence.db

data class UserEntity(
    val id: Long?,
    val username: String,
    val firstName: String,
    val lastName: String,
    val email: String,
    val imageUrl: String?,
)
