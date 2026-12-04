package cat.xlagunas.user.auth

import cat.xlagunas.user.User
import kotlinx.coroutines.flow.Flow

interface AuthenticationRepository {
    suspend fun registerUser(user: User)

    suspend fun findUser(): User?

    fun getUser(): Flow<User>

    suspend fun login(authenticationCredentials: AuthenticationCredentials)

    fun authToken(): String?

    fun isAuthTokenAvailable(): Boolean

    fun insertAuthToken(token: String)

    fun deleteAuthToken()

    suspend fun refreshToken()

    fun isUserLoggedIn(): Flow<Boolean>

    suspend fun logoutUser()
}
