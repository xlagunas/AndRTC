package cat.xlagunas.core.persistence

import io.reactivex.subjects.BehaviorSubject
import kotlinx.coroutines.flow.StateFlow

interface AuthDataStore {
    fun authToken(): String?

    fun isAuthTokenAvailable(): Boolean

    fun insertAuthToken(token: String)

    fun deleteAuthToken()

    fun getCurrentUserId(): Long

    fun updateCurrentUserId(userId: Long)

    fun getCurrentUserIdFlowable(): BehaviorSubject<Long>

    fun observeCurrentUserId(): StateFlow<Long>

    fun deleteUserPreferences()
}
