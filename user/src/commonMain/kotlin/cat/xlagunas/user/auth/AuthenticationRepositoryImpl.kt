package cat.xlagunas.user.auth

import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.core.persistence.KeyValueStore
import cat.xlagunas.core.persistence.db.UserDao
import cat.xlagunas.core.scheduler.CoroutineDispatchers
import cat.xlagunas.user.User
import cat.xlagunas.user.UserConverter
import co.touchlab.kermit.Logger
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private val log = Logger.withTag("AuthenticationRepositoryImpl")

// A single instance, so the lock covers every caller.
@SingleIn(AppScope::class)
@Inject
class AuthenticationRepositoryImpl(
    private val authenticationApi: AuthenticationApi,
    private val userDao: UserDao,
    private val userConverter: UserConverter,
    private val dispatchers: CoroutineDispatchers,
    private val dataStore: AuthDataStore,
    private val settings: KeyValueStore,
) : AuthenticationRepository {
    private val sessionLock = Mutex()

    override suspend fun findUser(): User? = userDao.findUser()?.let(userConverter::toUser)

    // The DAO's Flow runs its query when collected, so errors (e.g. a closed database) reach the
    // collector instead of being thrown here.
    override fun isUserLoggedIn(): Flow<Boolean> = userDao.observeUserCount().map { count -> count > 0 }

    override fun getUser(): Flow<User> = userDao.observeUser().filterNotNull().map(userConverter::toUser)

    override suspend fun registerUser(user: User) {
        authenticationApi.registerUser(userConverter.toUserDto(user))
    }

    override suspend fun login(authenticationCredentials: AuthenticationCredentials) {
        val authToken =
            authenticationApi.loginUser(
                AuthDto(
                    authenticationCredentials.username,
                    authenticationCredentials.password,
                ),
            )
        startSession(authToken.token)
    }

    override suspend fun startSession(token: String) = sessionLock.withLock { replaceSession(token) }

    private suspend fun replaceSession(token: String) {
        // The token of the session already stored, which a failed attempt leaves in place.
        val previousToken = dataStore.authToken().takeIf { userDao.findUser() != null }
        var persisted = false
        try {
            withContext(dispatchers.io) { insertAuthToken(token) }
            val entity = userConverter.toUserEntity(authenticationApi.getUser())
            // Validate before any write, so a response without id leaves no user row behind.
            val userId = entity.id ?: throw IllegalStateException()
            withContext(dispatchers.io) {
                userDao.replace(entity)
                dataStore.updateCurrentUserId(userId)
                persisted = true
            }
            log.i("Successfully logged in user")
        } catch (e: Throwable) {
            // A failure (or cancellation) after the token was issued must not leave a
            // half-logged-in token behind: the interceptor would attach it to every later
            // request. Runs outside withContext, which would refuse to start in a cancelled
            // coroutine. Once the login is fully persisted (row and current user id) the token
            // is kept, so a late cancellation cannot leave a user row without a token.
            if (!persisted) {
                if (previousToken != null) insertAuthToken(previousToken) else dataStore.deleteAuthToken()
            }
            throw e
        }
    }

    override suspend fun refreshUser() {
        val entity = userConverter.toUserEntity(authenticationApi.getUser())
        checkNotNull(entity.id)
        userDao.replace(entity)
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
            userDao.clearAll()
            settings.clear()
        }
    }
}
