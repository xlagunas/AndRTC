package cat.xlagunas.call

interface IceServerRepository {
    /** The servers for a call that starts now: their credentials are the user's and they expire. */
    suspend fun getIceServers(): List<IceServer>
}
