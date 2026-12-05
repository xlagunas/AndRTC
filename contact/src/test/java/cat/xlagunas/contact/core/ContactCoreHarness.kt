package cat.xlagunas.contact.core

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import cat.xlagunas.contact.data.ContactCacheImpl
import cat.xlagunas.contact.data.ContactRepositoryImpl
import cat.xlagunas.contact.data.ContactsApi
import cat.xlagunas.contact.data.FriendConverter
import cat.xlagunas.contact.data.LocalContactDataSource
import cat.xlagunas.contact.data.RemoteContactDataSource
import cat.xlagunas.contact.ui.ContactViewModel
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.core.persistence.db.FriendDao
import cat.xlagunas.core.persistence.db.FriendEntity
import cat.xlagunas.core.persistence.db.UserDao
import cat.xlagunas.core.persistence.db.UserEntity
import cat.xlagunas.core.persistence.db.androidSqlDriver
import cat.xlagunas.core.persistence.db.createVivDatabase
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.RecordingNavigator
import cat.xlagunas.test.utils.StateRecorder
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.user.auth.AuthHeaderInterceptor
import cat.xlagunas.user.auth.AuthPreferenceDataStore
import com.google.gson.Gson
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * The contact feature wired by hand with its production classes. Only HTTP ([FakeBackend]),
 * navigation and the clock are fakes.
 */
class ContactCoreHarness(
    backend: FakeBackend,
    rule: CoreTestRule,
) {
    private val context: Context = ApplicationProvider.getApplicationContext()

    val navigator = RecordingNavigator()
    val time = FakeTimeProvider()

    val settings = MapSettings(java.util.concurrent.ConcurrentHashMap())
    val dataStore: AuthDataStore = AuthPreferenceDataStore(settings)

    // In-memory database on the Android driver (foreign keys on), shared by both DAOs.
    val driver: SqlDriver =
        androidSqlDriver(context, null).also {
            // The driver opens its connection on first use. Open it now, so a test that closes the
            // driver gets a closed database (queries throw) instead of a fresh one on the next query.
            it.executeQuery(null, "PRAGMA user_version", { QueryResult.Unit }, 0)
        }
    private val database = createVivDatabase(driver)

    val userDao: UserDao = UserDao(database, rule.dispatchers)
    val friendDao: FriendDao = FriendDao(database, rule.dispatchers)

    private val finishedCalls = StateRecorder<Unit>()

    private val client =
        HttpClientFactory.okHttpClient(listOf(AuthHeaderInterceptor(dataStore))).also { client ->
            // Retrofit's suspend `await` resumes the continuation inside the OkHttp callback. With
            // CoreTestRule's unconfined test dispatchers (including Dispatchers.Main) the
            // ViewModel/repository work after the call runs inline there, so OkHttp's idle callback
            // fires only after that work has finished. A confined dispatcher (e.g.
            // StandardTestDispatcher) would break this guarantee.
            client.dispatcher.idleCallback = Runnable { finishedCalls.record(Unit) }
        }

    private val retrofit = HttpClientFactory.retrofit(backend.url, client, Gson())

    private val converter = FriendConverter()
    private val remote = RemoteContactDataSource(retrofit.create(ContactsApi::class.java), converter)
    private val local = LocalContactDataSource(friendDao, dataStore, converter)
    private val cache = ContactCacheImpl(settings, time)
    private val repository = ContactRepositoryImpl(local, remote, cache, rule.dispatchers)

    fun contactViewModel() = ContactViewModel(repository, dataStore, navigator)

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

    /** Waits until [count] HTTP calls have completely finished, including the ViewModel/repository work that runs inline after them. */
    fun awaitCallsFinished(count: Int = 1) {
        finishedCalls.awaitCount(count)
    }

    fun close() {
        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
        driver.close()
    }
}
