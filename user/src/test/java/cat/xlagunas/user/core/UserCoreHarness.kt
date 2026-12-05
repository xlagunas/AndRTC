package cat.xlagunas.user.core

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import app.cash.sqldelight.db.SqlDriver
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.core.persistence.db.FriendDao
import cat.xlagunas.core.persistence.db.UserDao
import cat.xlagunas.core.persistence.db.UserEntity
import cat.xlagunas.core.persistence.db.createVivDatabase
import cat.xlagunas.push.PushTokenApi
import cat.xlagunas.push.PushTokenRepositoryImpl
import cat.xlagunas.test.db.jdbcInMemoryDriver
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.FakePushTokenProvider
import cat.xlagunas.test.utils.RecordingNavigator
import cat.xlagunas.test.utils.StateRecorder
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.user.UserConverter
import cat.xlagunas.user.auth.AuthHeaderInterceptor
import cat.xlagunas.user.auth.AuthPreferenceDataStore
import cat.xlagunas.user.auth.AuthenticationApi
import cat.xlagunas.user.auth.AuthenticationRepositoryImpl
import cat.xlagunas.user.login.LoginViewModel
import cat.xlagunas.user.profile.ProfileViewModel
import cat.xlagunas.user.register.RegisterViewModel
import com.google.gson.Gson
import com.russhwolf.settings.MapSettings
import com.russhwolf.settings.Settings
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.time.Duration

/**
 * The user feature wired by hand with its production classes. Only HTTP ([FakeBackend]),
 * navigation and Firebase are fakes.
 *
 * Retrofit's suspend calls resume their coroutine inside the OkHttp callback. The Ktor push
 * token client shares this OkHttpClient (its interceptors, dispatcher and idle callback) and
 * resumes on `dispatchers.io`, which is the unconfined test dispatcher, so its work also runs
 * inline on the OkHttp thread and [awaitHttpIdle] covers it. With CoreTestRule's unconfined test
 * dispatchers (including Dispatchers.Main), the ViewModel and repository work after each call
 * runs inline on that OkHttp thread, so OkHttp's idle callback fires only after it has finished;
 * a confined dispatcher (e.g. StandardTestDispatcher) would break this. Use [awaitHttpIdle]
 * before asserting that something did not happen. [close] clears the ViewModels (cancelling
 * their coroutines) and closes the database.
 */
class UserCoreHarness(
    backend: FakeBackend,
    rule: CoreTestRule,
) {
    private val dispatchers = rule.dispatchers

    val navigator = RecordingNavigator()
    val pushTokenProvider = FakePushTokenProvider()

    val settings: Settings = MapSettings(java.util.concurrent.ConcurrentHashMap())
    val dataStore: AuthDataStore = AuthPreferenceDataStore(settings)

    // In-memory database on the JDBC driver (foreign keys on), shared by both DAOs.
    val driver: SqlDriver = jdbcInMemoryDriver()
    private val database = createVivDatabase(driver)

    val userDao: UserDao = UserDao(database, dispatchers)
    val friendDao: FriendDao = FriendDao(database, dispatchers)

    private val httpClient: OkHttpClient = HttpClientFactory.okHttpClient(listOf(AuthHeaderInterceptor(dataStore)))
    private val httpIdleLock = ReentrantLock()
    private val httpIdle = httpIdleLock.newCondition()

    init {
        // The harness owns this client, so this is its only idle callback.
        httpClient.dispatcher.idleCallback = Runnable { httpIdleLock.withLock { httpIdle.signalAll() } }
    }

    private val retrofit = HttpClientFactory.retrofit(backend.url, httpClient, Gson())

    private val viewModelStore = ViewModelStore()
    private val viewModelCount = AtomicInteger(0)

    private val authenticationRepository =
        AuthenticationRepositoryImpl(
            retrofit.create(AuthenticationApi::class.java),
            userDao,
            UserConverter(),
            dispatchers,
            dataStore,
            settings,
        )

    private val pushTokenRepository =
        PushTokenRepositoryImpl(
            pushTokenProvider,
            PushTokenApi(
                HttpClientFactory.ktorClient(
                    OkHttp.create {
                        preconfigured = httpClient
                        dispatcher = dispatchers.io
                    },
                    backend.url,
                ),
            ),
            dispatchers,
        )

    fun loginViewModel() = viewModel { LoginViewModel(authenticationRepository, pushTokenRepository, navigator) }

    fun registerViewModel() = viewModel { RegisterViewModel(authenticationRepository, navigator) }

    fun profileViewModel() = viewModel { ProfileViewModel(authenticationRepository, pushTokenRepository, navigator) }

    /**
     * Returns once the HTTP client has no running or queued calls, i.e. every response
     * callback (and the coroutine work it resumes) has finished. Fails after [timeout].
     */
    fun awaitHttpIdle(timeout: Duration = StateRecorder.DEFAULT_TIMEOUT) {
        val dispatcher = httpClient.dispatcher
        httpIdleLock.withLock {
            var remaining = timeout.inWholeNanoseconds
            var busy = dispatcher.runningCallsCount() + dispatcher.queuedCallsCount()
            while (busy > 0 && remaining > 0) {
                remaining = httpIdle.awaitNanos(remaining)
                busy = dispatcher.runningCallsCount() + dispatcher.queuedCallsCount()
            }
            if (busy > 0) throw AssertionError("HTTP client still had $busy calls after $timeout")
        }
    }

    fun givenLoggedInUser(id: Long = 3) {
        runBlocking { userDao.insert(UserEntity(id, "anna", "Anna", "Puig", "anna@example.com", null)) }
        dataStore.insertAuthToken("token-123")
        dataStore.updateCurrentUserId(id)
    }

    fun close() {
        viewModelStore.clear()
        driver.close()
    }

    private inline fun <reified T : ViewModel> viewModel(crossinline create: () -> T): T {
        val factory =
            object : ViewModelProvider.Factory {
                override fun <V : ViewModel> create(modelClass: Class<V>): V = modelClass.cast(create())!!
            }
        return ViewModelProvider(viewModelStore, factory)["viewModel-${viewModelCount.incrementAndGet()}", T::class.java]
    }
}
