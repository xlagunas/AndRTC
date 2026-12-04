package cat.xlagunas.user.core

import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.core.persistence.db.UserEntity
import cat.xlagunas.core.persistence.db.VivDatabase
import cat.xlagunas.push.PushTokenApi
import cat.xlagunas.push.PushTokenRepositoryImpl
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.FakePushTokenProvider
import cat.xlagunas.test.utils.RecordingNavigator
import cat.xlagunas.test.utils.StateRecorder
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.recordStates
import cat.xlagunas.user.UserConverter
import cat.xlagunas.user.auth.AuthHeaderInterceptor
import cat.xlagunas.user.auth.AuthPreferenceDataStore
import cat.xlagunas.user.auth.AuthenticationApi
import cat.xlagunas.user.auth.AuthenticationRepositoryImpl
import cat.xlagunas.user.login.LoginViewModel
import cat.xlagunas.user.profile.ProfileViewModel
import cat.xlagunas.user.register.RegisterViewModel
import com.google.gson.Gson
import okhttp3.OkHttpClient
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.time.Duration

/**
 * The user feature wired by hand with its production classes. Only HTTP ([FakeBackend]),
 * navigation and Firebase are fakes.
 *
 * Retrofit's suspend calls resume their coroutine inside the OkHttp callback. With
 * CoreTestRule's unconfined test dispatchers (including Dispatchers.Main) the ViewModel and
 * repository work after each call runs inline on that OkHttp thread, so OkHttp's idle callback
 * fires only after it has finished; a confined dispatcher (e.g. StandardTestDispatcher) would
 * break this. Use [awaitHttpIdle] before asserting that something did not happen. [close]
 * stops the recorders made with [record], clears the ViewModels (cancelling their coroutines)
 * and closes the database.
 */
class UserCoreHarness(
    backend: FakeBackend,
    rule: CoreTestRule,
) {
    private val dispatchers = rule.dispatchers
    private val context: Context = ApplicationProvider.getApplicationContext()

    val navigator = RecordingNavigator()
    val pushTokenProvider = FakePushTokenProvider()

    // Same preferences file as ApplicationModule.provideSharedPreference.
    val sharedPreferences: SharedPreferences = context.getSharedPreferences("preferences", Context.MODE_PRIVATE)
    val dataStore: AuthDataStore = AuthPreferenceDataStore(sharedPreferences)

    // Main-thread queries are allowed because the unconfined test dispatchers run Room calls on
    // the calling (test or OkHttp) thread.
    val database: VivDatabase =
        Room.inMemoryDatabaseBuilder(context, VivDatabase::class.java)
            .allowMainThreadQueries()
            .build()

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
    private val recorders = CopyOnWriteArrayList<StateRecorder<*>>()

    private val authenticationRepository =
        AuthenticationRepositoryImpl(
            retrofit.create(AuthenticationApi::class.java),
            database.userDao(),
            UserConverter(),
            dispatchers,
            dataStore,
            database,
            sharedPreferences,
        )

    private val pushTokenRepository =
        PushTokenRepositoryImpl(
            pushTokenProvider,
            retrofit.create(PushTokenApi::class.java),
            dispatchers,
        )

    fun loginViewModel() = viewModel { LoginViewModel(authenticationRepository, pushTokenRepository, navigator) }

    fun registerViewModel() = viewModel { RegisterViewModel(authenticationRepository, navigator) }

    fun profileViewModel() = viewModel { ProfileViewModel(authenticationRepository, pushTokenRepository, navigator) }

    /** Records [source] like [recordStates]; [close] stops the recorder. */
    fun <T> record(source: LiveData<T>): StateRecorder<T> = recordStates(source).also { recorders.add(it) }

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
        database.userDao().insert(UserEntity(id, "anna", "Anna", "Puig", "anna@example.com", null))
        dataStore.insertAuthToken("token-123")
        dataStore.updateCurrentUserId(id)
    }

    fun close() {
        recorders.forEach { it.close() }
        viewModelStore.clear()
        database.close()
    }

    private inline fun <reified T : ViewModel> viewModel(crossinline create: () -> T): T {
        val factory =
            object : ViewModelProvider.Factory {
                override fun <V : ViewModel> create(modelClass: Class<V>): V = modelClass.cast(create())!!
            }
        return ViewModelProvider(viewModelStore, factory)["viewModel-${viewModelCount.incrementAndGet()}", T::class.java]
    }
}
