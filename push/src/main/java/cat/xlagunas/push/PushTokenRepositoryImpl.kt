package cat.xlagunas.push

import cat.xlagunas.core.scheduler.CoroutineDispatchers
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import javax.inject.Inject

private val log = Logger.withTag("PushTokenRepositoryImpl")

class PushTokenRepositoryImpl
    @Inject
    constructor(
        private val pushTokenProvider: PushTokenProvider,
        private val pushTokenApi: PushTokenApi,
        private val dispatchers: CoroutineDispatchers,
    ) : PushTokenRepository {
        override suspend fun invalidatePushToken() {
            withContext(dispatchers.io) { pushTokenProvider.invalidatePushToken() }
        }

        override fun isPushTokenRegistered(): Boolean {
            return pushTokenProvider.isTokenRegistered()
        }

        override fun markPushTokenAsRegistered() {
            pushTokenProvider.markTokenAsRegistered()
        }

        override suspend fun addPushToken(token: PushTokenDto) {
            pushTokenApi.addPushToken(token)
        }

        override suspend fun registerPushToken() {
            val token = withContext(dispatchers.io) { pushTokenProvider.getPushToken() }
            registerPushToken(token)
        }

        override suspend fun registerPushToken(token: String) {
            log.d("Starting token registration")
            try {
                addPushToken(PushTokenDto(token))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                pushTokenProvider.clearTokenRegistration()
                throw e
            }
            pushTokenProvider.markTokenAsRegistered()
            log.d("Push token successfully registered")
        }
    }
