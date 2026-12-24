package cat.xlagunas.user.core

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.cash.sqldelight.db.SqlDriver
import cat.xlagunas.core.message.AppMessages
import cat.xlagunas.core.navigation.HomeEntry
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.core.persistence.KeyValueStore
import cat.xlagunas.core.persistence.db.FriendDao
import cat.xlagunas.core.persistence.db.UserDao
import cat.xlagunas.core.persistence.db.UserEntity
import cat.xlagunas.core.persistence.db.createVivDatabase
import cat.xlagunas.push.PushTokenApi
import cat.xlagunas.push.PushTokenRepositoryImpl
import cat.xlagunas.test.db.inMemoryDriver
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.FakeNotificationAccess
import cat.xlagunas.test.utils.FakePushTokenProvider
import cat.xlagunas.test.utils.InMemoryKeyValueStore
import cat.xlagunas.test.utils.RecordingNavigator
import cat.xlagunas.test.utils.StateRecorder
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.user.UserConverter
import cat.xlagunas.user.auth.AuthHeaderPlugin
import cat.xlagunas.user.auth.AuthPreferenceDataStore
import cat.xlagunas.user.auth.AuthenticationApi
import cat.xlagunas.user.auth.AuthenticationRepositoryImpl
import cat.xlagunas.user.login.LoginCompletion
import cat.xlagunas.user.login.LoginViewModel
import cat.xlagunas.user.notifications.NotificationsViewModel
import cat.xlagunas.user.profile.ProfileViewModel
import cat.xlagunas.user.register.RegisterViewModel
import cat.xlagunas.user.social.PendingSocialLogin
import cat.xlagunas.user.social.SocialApi
import cat.xlagunas.user.social.SocialLoginViewModel
import cat.xlagunas.user.social.SocialRegisterViewModel
import cat.xlagunas.user.social.SocialRepository
import cat.xlagunas.user.social.SocialRepositoryImpl
import cat.xlagunas.user.social.SocialSignOut
import io.ktor.client.HttpClient
import kotlinx.coroutines.runBlocking
import kotlin.time.Duration

/**
 * The user feature wired by hand with its production classes. Only HTTP ([FakeBackend]),
 * navigation and Firebase are fakes.
 *
 * One Ktor client (with the auth header plugin) serves the user and push token APIs over
 * [FakeBackend.engine]. With CoreTestRule's unconfined test dispatchers (including
 * Dispatchers.Main), the ViewModel and repository work after each call resumes inline on the
 * backend's engine thread, which the backend counts as busy until that work has finished, so
 * [awaitHttpIdle] covers it; a confined dispatcher (e.g. StandardTestDispatcher) would break
 * this. Use [awaitHttpIdle] before asserting that something did not happen. [close] clears the
 * ViewModels (cancelling their coroutines) and closes the database.
 */
class UserCoreHarness(
    private val backend: FakeBackend,
    rule: CoreTestRule,
) {
    private val dispatchers = rule.dispatchers

    val navigator = RecordingNavigator()
    val pushTokenProvider = FakePushTokenProvider()
    val appMessages = AppMessages()
    val pendingSocialLogin = PendingSocialLogin()
    val notificationAccess = FakeNotificationAccess()
    val socialSignOut = FakeSocialSignOut()
    private val applicationScope = rule.testScope

    val settings: KeyValueStore = InMemoryKeyValueStore()
    val dataStore: AuthDataStore = AuthPreferenceDataStore(settings)

    // In-memory database on the JDBC driver (foreign keys on), shared by both DAOs.
    val driver: SqlDriver = inMemoryDriver()
    private val database = createVivDatabase(driver)

    val userDao: UserDao = UserDao(database, dispatchers)
    val friendDao: FriendDao = FriendDao(database, dispatchers)

    private val ktorClient: HttpClient =
        HttpClientFactory.ktorClient(backend.engine, backend.url) { install(AuthHeaderPlugin(dataStore)) }

    private val viewModelStore = ViewModelStore()
    private var viewModelCount = 0

    val authenticationRepository =
        AuthenticationRepositoryImpl(
            AuthenticationApi(ktorClient),
            userDao,
            UserConverter(),
            dispatchers,
            dataStore,
            settings,
        )

    private val pushTokenRepository =
        PushTokenRepositoryImpl(
            pushTokenProvider,
            PushTokenApi(ktorClient),
            dispatchers,
        )

    fun socialRepository(): SocialRepository = SocialRepositoryImpl(SocialApi(ktorClient), authenticationRepository)

    private val loginCompletion = LoginCompletion(authenticationRepository, pushTokenRepository, homeEntry(), appMessages)

    fun loginViewModel() =
        viewModel {
            LoginViewModel(authenticationRepository, loginCompletion, navigator, socialRepository(), pendingSocialLogin)
        }

    fun socialLoginViewModel() = viewModel { SocialLoginViewModel(socialRepository(), pendingSocialLogin, loginCompletion, navigator) }

    fun notificationsViewModel() = viewModel { NotificationsViewModel(homeEntry()) }

    fun registerViewModel() = viewModel { RegisterViewModel(authenticationRepository, navigator) }

    fun profileViewModel() =
        viewModel {
            ProfileViewModel(
                authenticationRepository,
                pushTokenRepository,
                navigator,
                notificationAccess,
                socialRepository(),
                socialSignOut,
                applicationScope,
            )
        }

    fun socialRegisterViewModel() =
        viewModel { SocialRegisterViewModel(socialRepository(), pendingSocialLogin, loginCompletion, navigator) }

    /** Clears every ViewModel, as leaving its screen does. */
    fun leaveScreens() = viewModelStore.clear()

    /**
     * Returns once the backend has no request in flight and the client work each response
     * resumed (repository, ViewModel) has finished. Fails after [timeout].
     */
    fun awaitHttpIdle(timeout: Duration = StateRecorder.DEFAULT_TIMEOUT) = backend.awaitIdle(timeout)

    fun givenLoggedInUser(id: Long = 3) {
        runBlocking { userDao.insert(UserEntity(id, "anna", "Anna", "Puig", "anna@example.com", null)) }
        dataStore.insertAuthToken("token-123")
        dataStore.updateCurrentUserId(id)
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

    private fun homeEntry() = HomeEntry(navigator, notificationAccess, settings)

    private inline fun <reified T : ViewModel> viewModel(crossinline create: () -> T): T {
        val factory = viewModelFactory { initializer { create() } }
        return ViewModelProvider.create(viewModelStore, factory)["viewModel-${viewModelCount++}", T::class]
    }
}

/** Counts the Google sign-outs; [onSignOut] can fail or suspend. */
class FakeSocialSignOut : SocialSignOut {
    var calls = 0
    var onSignOut: suspend () -> Unit = {}

    override suspend fun signOut() {
        calls++
        onSignOut()
    }
}
