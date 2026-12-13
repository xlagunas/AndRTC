package cat.xlagunas.user.auth

import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.core.persistence.KeyValueStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

class AuthPreferenceDataStore
    @Inject
    constructor(
        private val settings: KeyValueStore,
    ) : AuthDataStore {
        private val currentUserId = MutableStateFlow(getCurrentUserId())

        companion object {
            private const val TOKEN = "token_preferences"
            private const val USER_ID = "current_user_preference"
        }

        override fun authToken(): String? = settings.getString(TOKEN)

        override fun isAuthTokenAvailable(): Boolean = settings.contains(TOKEN)

        override fun insertAuthToken(token: String) = settings.putString(TOKEN, token)

        override fun deleteAuthToken() = settings.remove(TOKEN)

        override fun updateCurrentUserId(userId: Long) {
            // Persist before notifying: subscribers read getCurrentUserId() while handling the event.
            settings.putLong(USER_ID, userId)
            currentUserId.value = userId
        }

        override fun getCurrentUserId(): Long = settings.getLong(USER_ID, -1L)

        override fun observeCurrentUserId(): StateFlow<Long> = currentUserId.asStateFlow()

        override fun deleteUserPreferences() {
            settings.remove(USER_ID)
            currentUserId.value = -1
        }
    }
