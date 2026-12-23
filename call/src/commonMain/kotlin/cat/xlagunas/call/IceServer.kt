package cat.xlagunas.call

/** A STUN or TURN server that helps the peers of a call reach each other. STUN has no credentials. */
class IceServer(
    val urls: List<String>,
    val username: String? = null,
    val credential: String? = null,
)
