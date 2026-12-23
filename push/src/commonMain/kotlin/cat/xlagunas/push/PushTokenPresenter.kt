package cat.xlagunas.push

import cat.xlagunas.core.di.ApplicationScope
import cat.xlagunas.core.persistence.AuthDataStore
import co.touchlab.kermit.Logger
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private val log = Logger.withTag("PushTokenPresenter")

@Inject
class PushTokenPresenter(
    private val pushTokenRepository: PushTokenRepository,
    private val authDataStore: AuthDataStore,
    @ApplicationScope private val scope: CoroutineScope,
) {
    /**
     * Sends the token the platform just handed over. Logged-out users register theirs on login.
     *
     * Android calls it when Firebase rotates the token. iOS must call it on every launch: Apple asks
     * apps to register each time they start and forward the token, without caching it.
     */
    fun onNewToken(token: String) {
        if (!authDataStore.isAuthTokenAvailable()) {
            log.d("New push token received while logged out, not registering it")
            return
        }
        scope.launch {
            try {
                pushTokenRepository.registerPushToken(token)
                log.d("Rotated push token registered")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                log.e("Error registering rotated push token", e)
            }
        }
    }
}
