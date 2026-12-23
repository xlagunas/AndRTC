package cat.xlagunas.viv.e2e

import cat.xlagunas.core.persistence.KeyValueStore
import cat.xlagunas.push.PushTokenProvider
import dev.zacsweers.metro.Inject

/** Push token provider that needs neither Google Play services nor Firebase. */
@Inject
class E2ePushTokenProvider(private val settings: KeyValueStore) : PushTokenProvider {
    override suspend fun getPushToken(): String = PUSH_TOKEN

    override fun isTokenRegistered() = settings.getBoolean(PUSH_TOKEN_REGISTERED, false)

    override fun markTokenAsRegistered() = settings.putBoolean(PUSH_TOKEN_REGISTERED, true)

    override fun clearTokenRegistration() = settings.remove(PUSH_TOKEN_REGISTERED)

    override suspend fun invalidatePushToken() = clearTokenRegistration()

    private companion object {
        const val PUSH_TOKEN = "e2e-push-token"
        const val PUSH_TOKEN_REGISTERED = "pushTokenRegistered"
    }
}
