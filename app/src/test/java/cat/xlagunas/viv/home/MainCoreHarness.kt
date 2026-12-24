package cat.xlagunas.viv.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import app.cash.sqldelight.db.SqlDriver
import cat.xlagunas.core.navigation.HomeEntry
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.core.persistence.KeyValueStore
import cat.xlagunas.core.persistence.db.FriendDao
import cat.xlagunas.core.persistence.db.UserDao
import cat.xlagunas.core.persistence.db.UserEntity
import cat.xlagunas.core.persistence.db.createVivDatabase
import cat.xlagunas.test.db.jdbcInMemoryDriver
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.FakeNotificationAccess
import cat.xlagunas.test.utils.InMemoryKeyValueStore
import cat.xlagunas.test.utils.RecordingNavigator
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.user.UserConverter
import cat.xlagunas.user.auth.AuthHeaderPlugin
import cat.xlagunas.user.auth.AuthPreferenceDataStore
import cat.xlagunas.user.auth.AuthenticationApi
import cat.xlagunas.user.auth.AuthenticationRepositoryImpl
import io.ktor.client.HttpClient
import kotlinx.coroutines.runBlocking

/**
 * The home screen wired by hand with its production classes. Only HTTP ([FakeBackend]) and
 * navigation are fakes. The ViewModel's coroutines run on CoreTestRule's unconfined test
 * dispatchers, but the DAO Flows re-run their queries when a table changes, so wait
 * with the bounded `await...` helpers. [close] clears the
 * ViewModels (cancelling their coroutines) and closes the database.
 */
class MainCoreHarness(
    private val backend: FakeBackend,
    rule: CoreTestRule,
) {
    val navigator = RecordingNavigator()
    val notificationAccess = FakeNotificationAccess()

    // Same preferences file as ApplicationModule.provideSharedPreference.
    private val settings: KeyValueStore = InMemoryKeyValueStore()
    private val dataStore: AuthDataStore = AuthPreferenceDataStore(settings)

    // In-memory database on the JDBC driver (foreign keys on), shared by both DAOs.
    val driver: SqlDriver = jdbcInMemoryDriver()
    private val database = createVivDatabase(driver)

    val userDao: UserDao = UserDao(database, rule.dispatchers)
    val friendDao: FriendDao = FriendDao(database, rule.dispatchers)

    private val ktorClient: HttpClient =
        HttpClientFactory.ktorClient(backend.engine, backend.url) { install(AuthHeaderPlugin(dataStore)) }

    private val viewModelStore = ViewModelStore()

    private val authenticationRepository =
        AuthenticationRepositoryImpl(
            AuthenticationApi(ktorClient),
            userDao,
            UserConverter(),
            rule.dispatchers,
            dataStore,
            settings,
        )

    private val homeEntry = HomeEntry(navigator, notificationAccess, settings)

    fun mainViewModel(): MainViewModel {
        val factory =
            object : ViewModelProvider.Factory {
                override fun <V : ViewModel> create(modelClass: Class<V>): V =
                    modelClass.cast(MainViewModel(authenticationRepository, navigator, homeEntry))!!
            }
        return ViewModelProvider(viewModelStore, factory)[MainViewModel::class.java]
    }

    fun givenLoggedInUser(id: Long = 3) {
        runBlocking { userDao.insert(UserEntity(id, "anna", "Anna", "Puig", "anna@example.com", null)) }
        dataStore.insertAuthToken("token-123")
        dataStore.updateCurrentUserId(id)
    }

    fun logoutUserRow() {
        runBlocking { userDao.deleteData() }
    }

    fun close() {
        viewModelStore.clear()
        try {
            // A state is published from inside an engine task, so a test can end while that task still has work queued.
            // Wait for it: it must not touch Dispatchers.Main after CoreTestRule reset it.
            backend.awaitIdle()
        } finally {
            ktorClient.close()
            driver.close()
        }
    }
}
