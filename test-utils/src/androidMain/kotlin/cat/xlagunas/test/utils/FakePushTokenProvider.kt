package cat.xlagunas.test.utils

import cat.xlagunas.push.PushTokenProvider
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Stands in for Firebase Messaging. Set [failure] to make token access throw, as when
 * Google Play services or the network are unavailable.
 */
class FakePushTokenProvider(var token: String = "push-token-1") : PushTokenProvider {
    @Volatile
    var failure: Throwable? = null

    @Volatile
    private var registered = false

    @Volatile
    var invalidations = 0
        private set

    /**
     * When set, [invalidatePushToken] counts the call, records [invalidationStarted] and blocks
     * until the latch is released (at most 10 seconds) before clearing the registration.
     */
    @Volatile
    var invalidationGate: CountDownLatch? = null

    /** One entry per [invalidatePushToken] call that reached [invalidationGate]. */
    val invalidationStarted = StateRecorder<Unit>()

    /** Every change of the registered flag: `true` when marked, `false` when cleared. */
    val registrationChanges = StateRecorder<Boolean>()

    override fun getPushToken(): String {
        failure?.let { throw it }
        return token
    }

    override fun isTokenRegistered(): Boolean = registered

    override fun markTokenAsRegistered() {
        registered = true
        registrationChanges.record(true)
    }

    override fun clearTokenRegistration() {
        registered = false
        registrationChanges.record(false)
    }

    override fun invalidatePushToken() {
        failure?.let { throw it }
        invalidations++
        invalidationGate?.let {
            invalidationStarted.record(Unit)
            it.await(10, TimeUnit.SECONDS)
        }
        registered = false
    }
}
