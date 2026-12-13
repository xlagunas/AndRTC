package cat.xlagunas.push

import cat.xlagunas.core.persistence.KeyValueStore
import com.google.android.gms.tasks.Tasks
import com.google.firebase.messaging.FirebaseMessaging
import javax.inject.Inject

class PushTokenProviderImpl
    @Inject
    constructor(private val settings: KeyValueStore) : PushTokenProvider {
        companion object {
            const val PUSH_TOKEN_REGISTERED = "pushTokenRegistered"
        }

        override fun getPushToken() = Tasks.await(FirebaseMessaging.getInstance().token)

        override fun isTokenRegistered() = settings.getBoolean(PUSH_TOKEN_REGISTERED, false)

        override fun markTokenAsRegistered() = settings.putBoolean(PUSH_TOKEN_REGISTERED, true)

        override fun clearTokenRegistration() = settings.remove(PUSH_TOKEN_REGISTERED)

        override fun invalidatePushToken() {
            Tasks.await(FirebaseMessaging.getInstance().deleteToken())
        }
    }
