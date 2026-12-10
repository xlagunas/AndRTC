package cat.xlagunas.contact.core

import app.cash.sqldelight.db.SqlDriver
import cat.xlagunas.contact.data.ContactCacheImpl
import cat.xlagunas.contact.data.ContactRepositoryImpl
import cat.xlagunas.contact.data.ContactsApi
import cat.xlagunas.contact.data.FriendConverter
import cat.xlagunas.contact.data.LocalContactDataSource
import cat.xlagunas.contact.data.RemoteContactDataSource
import cat.xlagunas.contact.ui.ContactViewModel
import cat.xlagunas.contact.ui.add.AddContactViewModel
import cat.xlagunas.core.message.AppMessages
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.core.persistence.db.FriendDao
import cat.xlagunas.core.persistence.db.FriendEntity
import cat.xlagunas.core.persistence.db.UserDao
import cat.xlagunas.core.persistence.db.UserEntity
import cat.xlagunas.core.persistence.db.createVivDatabase
import cat.xlagunas.test.db.jdbcInMemoryDriver
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.RecordingNavigator
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.user.auth.AuthHeaderPlugin
import cat.xlagunas.user.auth.AuthPreferenceDataStore
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * The contact feature wired by hand with its production classes. Only HTTP ([FakeBackend]),
 * navigation and the clock are fakes.
 */
class ContactCoreHarness(
    private val backend: FakeBackend,
    rule: CoreTestRule,
) {
    val navigator = RecordingNavigator()
    val time = FakeTimeProvider()
    val appMessages = AppMessages()

    val settings = MapSettings(java.util.concurrent.ConcurrentHashMap())
    val dataStore: AuthDataStore = AuthPreferenceDataStore(settings)

    // In-memory database on the JDBC driver (foreign keys on), shared by both DAOs.
    val driver: SqlDriver = jdbcInMemoryDriver()
    private val database = createVivDatabase(driver)

    val userDao: UserDao = UserDao(database, rule.dispatchers)
    val friendDao: FriendDao = FriendDao(database, rule.dispatchers)

    // With CoreTestRule's unconfined test dispatchers (including Dispatchers.Main) the
    // ViewModel/repository work after each call resumes inline on the backend's engine thread,
    // which FakeBackend.awaitIdle waits for. A confined dispatcher (e.g. StandardTestDispatcher)
    // would break this guarantee.
    private val ktorClient: HttpClient =
        HttpClientFactory.ktorClient(backend.engine, backend.url) { install(AuthHeaderPlugin(dataStore)) }

    private val converter = FriendConverter()
    private val remote = RemoteContactDataSource(ContactsApi(ktorClient), converter)
    private val local = LocalContactDataSource(friendDao, dataStore, converter)
    private val cache = ContactCacheImpl(settings, time)
    private val repository = ContactRepositoryImpl(local, remote, cache, rule.dispatchers)

    fun contactViewModel() = ContactViewModel(repository, dataStore, userDao, navigator, appMessages)

    fun addContactViewModel() = AddContactViewModel(repository)

    fun givenLoggedInUser(
        id: Long = 3,
        token: String = "token-123",
    ) {
        givenUser(id, "anna")
        dataStore.insertAuthToken(token)
        dataStore.updateCurrentUserId(id)
    }

    fun givenUser(
        id: Long,
        username: String,
    ) {
        runBlocking { userDao.insert(UserEntity(id, username, "Anna", "Puig", "$username@example.com", null)) }
    }

    fun givenStoredFriends(
        userId: Long,
        vararg friends: FriendEntity,
    ) {
        require(friends.all { it.userId == userId }) { "Friends must belong to user $userId" }
        runBlocking { friendDao.insert(friends.toList()) }
    }

    fun storedFriends(userId: Long): List<FriendEntity> = runBlocking { friendDao.observeUserFriends(userId).first() }

    fun givenValidCache() = givenCacheTimestamp(time.now)

    fun givenCacheTimestamp(millis: Long) {
        settings.putLong(ContactCacheImpl.LAST_MODIFIED_DATE, millis)
    }

    fun givenExpiredCache() {
        settings.remove(ContactCacheImpl.LAST_MODIFIED_DATE)
    }

    fun cacheTimestamp(): Long? =
        settings.takeIf { it.hasKey(ContactCacheImpl.LAST_MODIFIED_DATE) }
            ?.getLong(ContactCacheImpl.LAST_MODIFIED_DATE, 0L)

    /**
     * Waits until [count] HTTP calls have completely finished, including the ViewModel/repository work that runs inline after them.
     * It waits for the backend to go idle and then checks at least [count] requests were received (it does not wait for the count).
     */
    fun awaitCallsFinished(count: Int = 1) {
        backend.awaitIdle()
        if (backend.requests.size < count) throw AssertionError("Expected $count finished calls, got ${backend.requests.size}")
    }

    fun close() {
        ktorClient.close()
        driver.close()
    }
}
