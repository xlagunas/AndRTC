package cat.xlagunas.viv.di

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.os.Looper
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotSameInstanceAs
import assertk.assertions.isSameInstanceAs
import cat.xlagunas.contact.ui.ContactViewModel
import cat.xlagunas.contact.ui.add.AddContactViewModel
import cat.xlagunas.core.call.RingingCall
import cat.xlagunas.core.message.AppMessage
import cat.xlagunas.core.persistence.db.FriendEntity
import cat.xlagunas.core.persistence.db.UserEntity
import cat.xlagunas.core.push.MessageType
import cat.xlagunas.push.PushTokenProviderImpl
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.http.fixture
import cat.xlagunas.user.login.LoginViewModel
import cat.xlagunas.user.notifications.NotificationsViewModel
import cat.xlagunas.user.profile.ProfileViewModel
import cat.xlagunas.user.register.RegisterViewModel
import cat.xlagunas.user.social.SocialLoginViewModel
import cat.xlagunas.user.social.SocialRegisterViewModel
import cat.xlagunas.viv.BuildConfig
import cat.xlagunas.viv.home.MainViewModel
import cat.xlagunas.viv.push.PushMessageHandler
import com.chuckerteam.chucker.api.ChuckerInterceptor
import com.google.firebase.messaging.RemoteMessage
import dev.zacsweers.metro.createGraphFactory
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.net.ProxySelector
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * The application graph as the app builds it, checked only through its accessors and behaviour.
 * All its HTTP traffic goes to a [RecordingHttpProxy] on localhost.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ApplicationGraphTest {
    @get:Rule
    val rule = CoreTestRule()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val viewModelStore = ViewModelStore()
    private var viewModelCount = 0

    private val previousProxySelector: ProxySelector? = ProxySelector.getDefault()
    private val proxy = RecordingHttpProxy()
    private lateinit var graph: ApplicationComponent

    @Before
    fun setUp() {
        // Before the graph exists: OkHttp keeps the selector it finds when the client is built.
        ProxySelector.setDefault(proxy.selector)
        graph = createGraph(app)
    }

    @After
    fun tearDown() {
        // Also runs when setUp failed. The selector is global to the JVM, so it is restored whatever
        // else fails.
        try {
            viewModelStore.clear()
            if (::graph.isInitialized) awaitChucker()
        } finally {
            try {
                if (::graph.isInitialized) graph.sqlDriver().close()
            } finally {
                ProxySelector.setDefault(previousProxySelector)
                proxy.close()
            }
        }
    }

    private fun createGraph(app: Application): ApplicationComponent = createGraphFactory<ApplicationComponent.Factory>().create(app)

    @Test
    fun givenGraph_whenEachViewModelRequested_thenCreated() {
        VIEW_MODELS.forEach { modelClass ->
            assertThat(viewModel(modelClass)).isInstanceOf(modelClass.kotlin)
        }
    }

    @Test
    fun givenGraph_whenViewModelRequestedTwice_thenNewInstance() {
        VIEW_MODELS.forEach { modelClass ->
            assertThat(viewModel(modelClass)).isNotSameInstanceAs(viewModel(modelClass))
        }
    }

    @Test
    fun givenGraph_whenUnknownViewModelRequested_thenIllegalArgument() {
        assertFailure { viewModel(UnknownViewModel::class.java) }.isInstanceOf(IllegalArgumentException::class)
    }

    @Test
    fun givenGraph_whenViewModelSuperclassRequested_thenOneOfItsSubclassesCreated() {
        val created = viewModel(ViewModel::class.java)

        assertThat(VIEW_MODELS.count { it.isInstance(created) }).isEqualTo(1)
    }

    @Test
    fun givenGraph_whenScopedBindingRequestedTwice_thenSameInstance() {
        assertThat(graph.keyValueStore()).isSameInstanceAs(graph.keyValueStore())
        assertThat(graph.authTokenDataStore()).isSameInstanceAs(graph.authTokenDataStore())
        assertThat(graph.sqlDriver()).isSameInstanceAs(graph.sqlDriver())
        assertThat(graph.vivDatabase()).isSameInstanceAs(graph.vivDatabase())
        assertThat(graph.okHttpClient()).isSameInstanceAs(graph.okHttpClient())
        assertThat(graph.httpClient()).isSameInstanceAs(graph.httpClient())
        // Its lock only covers callers that share it.
        assertThat(graph.authenticationRepository()).isSameInstanceAs(graph.authenticationRepository())
    }

    @Test
    fun givenGraph_whenAppMessagePosted_thenOtherConsumerSeesIt() =
        runTest {
            assumeCleartextBackend()
            val login = viewModel(LoginViewModel::class.java)
            val contacts = viewModel(ContactViewModel::class.java)

            contacts.message.test(timeout = 10.seconds) {
                assertThat(awaitItem()).isEqualTo(null)

                login.login("anna", "secret")

                assertThat(awaitItem()).isEqualTo(AppMessage.WelcomeBack("anna"))
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun givenLoggedInUser_whenRequestFriendshipPushRouted_thenRosterRequested() {
        assertFriendshipPushRequestsRoster(MessageType.REQUEST_FRIENDSHIP)
    }

    @Test
    fun givenLoggedInUser_whenAcceptFriendshipPushRouted_thenRosterRequested() {
        assertFriendshipPushRequestsRoster(MessageType.ACCEPT_FRIENDSHIP)
    }

    @Test
    fun givenLoggedInUser_whenRejectFriendshipPushRouted_thenRosterRequested() {
        assertFriendshipPushRequestsRoster(MessageType.REJECT_FRIENDSHIP)
    }

    @Test
    fun givenCallPush_whenRouted_thenNotificationPosted() {
        givenLoggedInUser()
        runBlocking {
            graph.friendDao().insert(FriendEntity(2, USER_ID, "bernat", "Bernat", "bernat@example.com", "", "ACCEPTED"))
        }

        route("eventType" to MessageType.CREATE_CALL.name, "params" to fixture("push/incoming_call_params.json"))

        val notification = awaitNotification(RingingCall.NOTIFICATION_ID)
        assertThat(notification.channelId).isEqualTo("CALL_CHANNEL_ID")
        assertThat(notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString()).isEqualTo("Bernat")
    }

    @Test
    fun givenInjectedPushHandler_whenFriendshipPushReceived_thenRosterRequested() {
        assumeCleartextBackend()
        givenLoggedInUser()

        injectedPushHandler().onMessageReceived(remoteMessage("eventType" to MessageType.REQUEST_FRIENDSHIP.name))

        assertRosterRequestedAndStored()
    }

    @Test
    fun givenInjectedPushHandlerAndLoggedInUser_whenTokenRotated_thenRegistered() {
        assumeCleartextBackend()
        givenLoggedInUser()

        injectedPushHandler().onNewToken("rotated-token")

        val request = proxy.awaitRequest("/token/")
        assertThat(request.method).isEqualTo("PUT")
        assertThat(request.authorization).isEqualTo("token-123")
        assertThat(request.body).contains("\"rotated-token\"")
        // Also waits for the registration to finish, so nothing is still running at teardown.
        await { graph.keyValueStore().getBoolean(PushTokenProviderImpl.PUSH_TOKEN_REGISTERED, false).takeIf { it } }
    }

    /** Chucker keeps what it records on the phone, so the requests with an ID token or a nonce skip it. */
    @Test
    fun givenSocialRequest_whenSent_thenChuckerDoesNotRecordIt() {
        assumeCleartextBackend()
        forgetChuckerDatabase()
        val socialPaths = listOf("/auth/social", "/auth/social/register", "/auth/social/nonce", "/user/identities")

        runBlocking {
            socialPaths.forEach { path -> runCatching { graph.httpClient().post(path) { setBody("id-token") } } }
            graph.httpClient().get("/user/")
        }

        // The last request is recorded, so Chucker was recording all along.
        val recorded = await { chuckerPaths().takeIf { "/user/" in it } }
        assertThat(recorded.filter { it in socialPaths }).isEmpty()
    }

    /**
     * Chucker stores every request from a coroutine on the main dispatcher, after the response is
     * back. One still running while the rule swaps that dispatcher throws, and the next test that uses
     * runTest fails for it. The scope is private to Chucker, hence the reflection.
     */
    private fun awaitChucker() {
        val interceptor = graph.okHttpClient().interceptors.filterIsInstance<ChuckerInterceptor>().single()
        val scope = interceptor.privateField("collector").privateField("scope") as CoroutineScope
        runBlocking {
            withTimeout(10.seconds) { scope.coroutineContext.job.children.forEach { it.join() } }
        }
    }

    private fun Any.privateField(name: String): Any = javaClass.getDeclaredField(name).apply { isAccessible = true }.get(this)

    /**
     * Chucker keeps one repository per process, on the database of whichever test used it first.
     * The object is internal to Chucker, hence the reflection.
     */
    private fun forgetChuckerDatabase() {
        val provider = Class.forName("com.chuckerteam.chucker.internal.data.repository.RepositoryProvider")
        provider.getMethod("close").invoke(provider.getField("INSTANCE").get(null))
    }

    /** The paths of the requests Chucker stored, read from its own database. */
    private fun chuckerPaths(): List<String> {
        // Chucker stores from a coroutine started on the main looper, which this test thread has to run.
        shadowOf(Looper.getMainLooper()).idle()
        val database = app.getDatabasePath("chucker.db")
        if (!database.exists()) return emptyList()
        return try {
            SQLiteDatabase.openDatabase(database.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.rawQuery("SELECT path FROM transactions", null).use { cursor ->
                    generateSequence { if (cursor.moveToNext()) cursor.getString(0).orEmpty() else null }.toList()
                }
            }
        } catch (e: SQLiteException) {
            // Chucker is still creating its tables.
            emptyList()
        }
    }

    private fun assertFriendshipPushRequestsRoster(type: MessageType) {
        assumeCleartextBackend()
        givenLoggedInUser()

        route("eventType" to type.name)

        assertRosterRequestedAndStored()
    }

    private fun assertRosterRequestedAndStored() {
        val request = proxy.awaitRequest("/contact/list")
        assertThat(request.method).isEqualTo("GET")
        assertThat(request.authorization).isEqualTo("token-123")
        // Also waits for the refresh to be stored, so nothing is still writing when the database closes.
        val friends =
            runBlocking {
                withTimeout(10.seconds) { graph.friendDao().observeUserFriends(USER_ID).first { it.size == 2 } }
            }
        assertThat(friends.map { it.username }).containsExactlyInAnyOrder("jordi", "marta")
    }

    /** The proxy cannot answer inside a TLS tunnel, and the production backend is HTTPS. */
    private fun assumeCleartextBackend() {
        assumeTrue(BuildConfig.FLAVOR != "production")
    }

    private fun givenLoggedInUser() {
        runBlocking { graph.userDao().insert(UserEntity(USER_ID, "anna", "Anna", "Puig", "anna@example.com", null)) }
        graph.authTokenDataStore().insertAuthToken("token-123")
        graph.authTokenDataStore().updateCurrentUserId(USER_ID)
    }

    private fun route(vararg data: Pair<String, String>) {
        graph.pushMessageRouter().route(mapOf(*data))
    }

    private fun remoteMessage(vararg data: Pair<String, String>) = RemoteMessage.Builder("test@fcm").setData(mapOf(*data)).build()

    /** Without `onCreate`, which needs a [VivApplication]; its injection is done here instead. */
    private fun injectedPushHandler() = PushMessageHandler().also(graph::inject)

    /** A new key per call, so the store never hands back an earlier instance. */
    private fun <T : ViewModel> viewModel(modelClass: Class<T>): T =
        ViewModelProvider(viewModelStore, graph.viewModelProvider())["${viewModelCount++}", modelClass]

    private fun awaitNotification(id: Int): Notification {
        val notifications = shadowOf(app.getSystemService(NotificationManager::class.java))
        return await { notifications.getNotification(id) }
    }

    /** For effects that give no completion signal: polls until [value] is not null. */
    private fun <T : Any> await(value: () -> T?): T =
        runBlocking {
            withTimeout(10.seconds) {
                var result = value()
                while (result == null) {
                    delay(10.milliseconds)
                    result = value()
                }
                result
            }
        }

    private class UnknownViewModel : ViewModel()

    private companion object {
        const val USER_ID = 3L
        val VIEW_MODELS =
            listOf(
                RegisterViewModel::class.java,
                LoginViewModel::class.java,
                MainViewModel::class.java,
                ContactViewModel::class.java,
                AddContactViewModel::class.java,
                ProfileViewModel::class.java,
                SocialLoginViewModel::class.java,
                SocialRegisterViewModel::class.java,
                NotificationsViewModel::class.java,
            )
    }
}
