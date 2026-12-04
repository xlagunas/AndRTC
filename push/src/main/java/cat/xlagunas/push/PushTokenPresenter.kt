package cat.xlagunas.push

import cat.xlagunas.core.di.ApplicationScope
import cat.xlagunas.core.persistence.AuthDataStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

class PushTokenPresenter
    @Inject
    constructor(
        private val pushTokenRepository: PushTokenRepository,
        private val authDataStore: AuthDataStore,
        @ApplicationScope private val scope: CoroutineScope,
    ) {
        /** Sends a token Firebase just rotated. Logged-out users register theirs on login. */
        fun onNewToken(token: String) {
            if (!authDataStore.isAuthTokenAvailable()) {
                Timber.d("New push token received while logged out, not registering it")
                return
            }
            scope.launch {
                try {
                    pushTokenRepository.registerPushToken(token)
                    Timber.d("Rotated push token registered")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Error registering rotated push token")
                }
            }
        }
    }
