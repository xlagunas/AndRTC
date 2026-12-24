package cat.xlagunas.call

import dev.zacsweers.metro.Inject

@Inject
class IceServerRepositoryImpl(
    private val callApi: CallApi,
) : IceServerRepository {
    override suspend fun getIceServers(): List<IceServer> =
        callApi.getIceServers().iceServers.map { IceServer(it.urls, it.username, it.credential) }
}
