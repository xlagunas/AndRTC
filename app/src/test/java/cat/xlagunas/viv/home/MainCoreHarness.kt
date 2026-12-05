package cat.xlagunas.viv.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.core.persistence.db.FriendDao
import cat.xlagunas.core.persistence.db.UserDao
import cat.xlagunas.core.persistence.db.UserEntity
import cat.xlagunas.core.persistence.db.VivDatabase
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.RecordingNavigator
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.user.UserConverter
import cat.xlagunas.user.auth.AuthHeaderInterceptor
import cat.xlagunas.user.auth.AuthPreferenceDataStore
import cat.xlagunas.user.auth.AuthenticationApi
import cat.xlagunas.user.auth.AuthenticationRepositoryImpl
import com.google.gson.Gson
import com.russhwolf.settings.MapSettings
import com.russhwolf.settings.Settings
import kotlinx.coroutines.runBlocking

/**
 * The home screen wired by hand with its production classes. Only HTTP ([FakeBackend]) and
 * navigation are fakes. The ViewModel's coroutines run on CoreTestRule's unconfined test
 * dispatchers, but Room re-runs its Flow queries asynchronously when a table changes, so wait
 * with the bounded `await...` helpers. [close] clears the
 * ViewModels (cancelling their coroutines) and closes the database.
 */
class MainCoreHarness(
    backend: FakeBackend,
    rule: CoreTestRule,
) {
    private val context: Context = ApplicationProvider.getApplicationContext()

    val navigator = RecordingNavigator()

    // Same preferences file as ApplicationModule.provideSharedPreference.
    private val settings: Settings = MapSettings(java.util.concurrent.ConcurrentHashMap())
    private val dataStore: AuthDataStore = AuthPreferenceDataStore(settings)

    // Main-thread queries are allowed because the unconfined test dispatchers run Room calls on
    // the calling (test) thread.
    val database: VivDatabase =
        Room.inMemoryDatabaseBuilder(context, VivDatabase::class.java)
            .allowMainThreadQueries()
            // Room runs queries inline so state order is deterministic, as InstantTaskExecutorRule used to do.
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()

    val userDao: UserDao = database.userDao()
    val friendDao: FriendDao = database.friendDao()

    private val retrofit =
        HttpClientFactory.retrofit(
            backend.url,
            HttpClientFactory.okHttpClient(listOf(AuthHeaderInterceptor(dataStore))),
            Gson(),
        )

    private val viewModelStore = ViewModelStore()

    private val authenticationRepository =
        AuthenticationRepositoryImpl(
            retrofit.create(AuthenticationApi::class.java),
            userDao,
            UserConverter(),
            rule.dispatchers,
            dataStore,
            database,
            settings,
        )

    fun mainViewModel(): MainViewModel {
        val factory =
            object : ViewModelProvider.Factory {
                override fun <V : ViewModel> create(modelClass: Class<V>): V =
                    modelClass.cast(MainViewModel(authenticationRepository, navigator))!!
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
        database.close()
    }
}
