package cat.xlagunas.viv.di

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactlyInAnyOrder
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
import cat.xlagunas.viv.BuildConfig
import cat.xlagunas.viv.home.MainViewModel
import cat.xlagunas.viv.push.PushMessageHandler
import com.google.firebase.messaging.RemoteMessage
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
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
                NotificationsViewModel::class.java,
            )
    }
}
