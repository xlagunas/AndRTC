package cat.xlagunas.push

import cat.xlagunas.core.persistence.KeyValueStore
import dev.zacsweers.metro.Inject

@Inject
class PushTokenProviderImpl(
    private val settings: KeyValueStore,
    private val source: PushTokenSource,
) : PushTokenProvider {
    companion object {
        const val PUSH_TOKEN_REGISTERED = "pushTokenRegistered"
    }

    override suspend fun getPushToken(): String = source.getToken()

    override fun isTokenRegistered() = settings.getBoolean(PUSH_TOKEN_REGISTERED, false)

    override fun markTokenAsRegistered() = settings.putBoolean(PUSH_TOKEN_REGISTERED, true)

    override fun clearTokenRegistration() = settings.remove(PUSH_TOKEN_REGISTERED)

    override suspend fun invalidatePushToken() = source.deleteToken()
}
