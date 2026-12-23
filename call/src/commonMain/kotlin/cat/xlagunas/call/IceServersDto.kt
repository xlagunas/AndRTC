package cat.xlagunas.call

import kotlinx.serialization.Serializable

@Serializable
class IceServersDto(
    val iceServers: List<IceServerDto>,
)

@Serializable
class IceServerDto(
    val urls: List<String>,
    val username: String? = null,
    val credential: String? = null,
)
