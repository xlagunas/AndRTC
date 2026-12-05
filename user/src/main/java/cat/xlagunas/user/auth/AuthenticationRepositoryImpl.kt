package cat.xlagunas.user.auth

import android.content.SharedPreferences
import androidx.core.content.edit
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.core.persistence.db.UserDao
import cat.xlagunas.core.persistence.db.VivDatabase
import cat.xlagunas.core.scheduler.CoroutineDispatchers
import cat.xlagunas.user.User
import cat.xlagunas.user.UserConverter
import co.touchlab.kermit.Logger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject

private val log = Logger.withTag("AuthenticationRepositoryImpl")

class AuthenticationRepositoryImpl
    @Inject
    constructor(
        private val authenticationApi: AuthenticationApi,
        private val userDao: UserDao,
        private val userConverter: UserConverter,
        private val dispatchers: CoroutineDispatchers,
        private val dataStore: AuthDataStore,
        private val vivDatabase: VivDatabase,
        private val sharedPreferences: SharedPreferences,
    ) : AuthenticationRepository {
        override suspend fun findUser(): User? = userDao.findUser()?.let(userConverter::toUser)

        // Room's Flow runs its query when collected, so errors (e.g. a closed database) reach the
        // collector instead of being thrown here.
        override fun isUserLoggedIn(): Flow<Boolean> = userDao.observeUserCount().map { count -> count > 0 }

        override fun getUser(): Flow<User> = userDao.observeUser().filterNotNull().map(userConverter::toUser)

        override suspend fun registerUser(user: User) {
            authenticationApi.registerUser(userConverter.toUserDto(user))
        }

        override suspend fun login(authenticationCredentials: AuthenticationCredentials) {
            var persisted = false
            try {
                val authToken =
                    authenticationApi.loginUser(
                        AuthDto(
                            authenticationCredentials.username,
                            authenticationCredentials.password,
                        ),
                    )
                withContext(dispatchers.io) { insertAuthToken(authToken.token) }
                val entity = userConverter.toUserEntity(authenticationApi.getUser())
                // Validate before any write, so a response without id leaves no user row behind.
                val userId = entity.id ?: throw IllegalStateException()
                withContext(dispatchers.io) {
                    userDao.insert(entity)
                    dataStore.updateCurrentUserId(userId)
                    persisted = true
                }
                log.i("Successfully logged in user")
            } catch (e: Throwable) {
                // A failure (or cancellation) after /auth/ must not leave a half-logged-in token
                // behind: the interceptor would attach it to every later request. Runs outside
                // withContext, which would refuse to start in a cancelled coroutine. Once the
                // login is fully persisted (row and current user id) the token is kept, so a
                // late cancellation cannot leave a user row without a token.
                if (!persisted) dataStore.deleteAuthToken()
                throw e
            }
        }

        override fun authToken(): String? = dataStore.authToken()

        override fun isAuthTokenAvailable(): Boolean = dataStore.isAuthTokenAvailable()

        override fun insertAuthToken(token: String) = dataStore.insertAuthToken(token)

        override fun deleteAuthToken() = dataStore.deleteAuthToken()

        override suspend fun refreshToken() {
            val authToken = authenticationApi.refreshUserToken()
            withContext(dispatchers.io) { insertAuthToken(authToken.token) }
            log.i("Successfully refreshed token")
        }

        override suspend fun logoutUser() {
            withContext(dispatchers.io) {
                deleteAuthToken()
                dataStore.deleteUserPreferences()
                vivDatabase.clearAllTables()
                sharedPreferences.edit { clear() }
            }
        }
    }
