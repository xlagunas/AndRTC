package cat.xlagunas.viv.push

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.test.core.app.ApplicationProvider
import app.cash.sqldelight.db.SqlDriver
import cat.xlagunas.call.CallMessageProcessor
import cat.xlagunas.contact.data.ContactCacheImpl
import cat.xlagunas.contact.data.ContactRepositoryImpl
import cat.xlagunas.contact.data.ContactsApi
import cat.xlagunas.contact.data.FriendConverter
import cat.xlagunas.contact.data.LocalContactDataSource
import cat.xlagunas.contact.data.RemoteContactDataSource
import cat.xlagunas.contact.domain.TimeProvider
import cat.xlagunas.contact.ui.ContactsMessageProcessor
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.core.persistence.db.FriendDao
import cat.xlagunas.core.persistence.db.UserDao
import cat.xlagunas.core.persistence.db.UserEntity
import cat.xlagunas.core.persistence.db.androidSqlDriver
import cat.xlagunas.core.persistence.db.createVivDatabase
import cat.xlagunas.core.push.MessageProcessor
import cat.xlagunas.core.push.MessageType
import cat.xlagunas.push.MessageConverter
import cat.xlagunas.push.PushMessageRouter
import cat.xlagunas.push.PushTokenApi
import cat.xlagunas.push.PushTokenPresenter
import cat.xlagunas.push.PushTokenRepositoryImpl
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.FakePushTokenProvider
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.user.auth.AuthHeaderInterceptor
import cat.xlagunas.user.auth.AuthHeaderPlugin
import cat.xlagunas.user.auth.AuthPreferenceDataStore
import com.google.gson.Gson
import com.russhwolf.settings.MapSettings
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.robolectric.Shadows.shadowOf
import javax.inject.Provider
import kotlin.time.Duration.Companion.seconds

/**
 * Push routing and token rotation wired by hand with its production classes and the real processors. Only
 * HTTP ([FakeBackend]) and Firebase are fakes; notifications go to Robolectric's shadow.
 */
class PushCoreHarness(
    backend: FakeBackend,
    rule: CoreTestRule,
) {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val notificationManager: NotificationManager = context.getSystemService(NotificationManager::class.java)

    val pushTokenProvider = FakePushTokenProvider()

    val settings = MapSettings(java.util.concurrent.ConcurrentHashMap())
    val dataStore: AuthDataStore = AuthPreferenceDataStore(settings)

    // In-memory database on the Android driver (foreign keys on), shared by both DAOs.
    val driver: SqlDriver = androidSqlDriver(context, null)
    private val database = createVivDatabase(driver)

    val userDao: UserDao = UserDao(database, rule.dispatchers)
    val friendDao: FriendDao = FriendDao(database, rule.dispatchers)

    private val retrofit =
        HttpClientFactory.retrofit(
            backend.url,
            HttpClientFactory.okHttpClient(listOf(AuthHeaderInterceptor(dataStore))),
            Gson(),
        )

    private val ktorClient =
        HttpClientFactory.ktorClient(OkHttp.create(), backend.url) {
            install(AuthHeaderPlugin(dataStore))
        }

    private val contactsMessageProcessor =
        ContactsMessageProcessor(
            ContactRepositoryImpl(
                LocalContactDataSource(friendDao, dataStore, FriendConverter()),
                RemoteContactDataSource(retrofit.create(ContactsApi::class.java), FriendConverter()),
                ContactCacheImpl(settings, FixedTimeProvider),
                rule.dispatchers,
            ),
            rule.testScope,
        )

    private val callMessageProcessor: CallMessageProcessor

    init {
        notificationManager.createNotificationChannel(
            NotificationChannel(CALL_CHANNEL_ID, "Calls", NotificationManager.IMPORTANCE_HIGH),
        )
        callMessageProcessor =
            CallMessageProcessor(
                context,
                NotificationManagerCompat.from(context),
                CALL_CHANNEL_ID,
                Gson(),
                rule.testScope,
            )
    }

    // Same keys as PushMessageProcessorsModule.
    private val messageProcessors: Map<MessageType, Provider<MessageProcessor>> =
        mapOf(
            MessageType.REQUEST_FRIENDSHIP to Provider { contactsMessageProcessor },
            MessageType.ACCEPT_FRIENDSHIP to Provider { contactsMessageProcessor },
            MessageType.REJECT_FRIENDSHIP to Provider { contactsMessageProcessor },
            MessageType.CREATE_CALL to Provider { callMessageProcessor },
        )

    val router = PushMessageRouter(MessageConverter(), messageProcessors)

    val pushTokenPresenter =
        PushTokenPresenter(
            PushTokenRepositoryImpl(pushTokenProvider, PushTokenApi(ktorClient), rule.dispatchers),
            dataStore,
            rule.testScope,
        )

    fun notifications(): List<Notification> = shadowOf(notificationManager).allNotifications

    fun givenLoggedInUser(id: Long = 3) {
        runBlocking { userDao.insert(UserEntity(id, "anna", "Anna", "Puig", "anna@example.com", null)) }
        dataStore.insertAuthToken("token-123")
        dataStore.updateCurrentUserId(id)
    }

    fun friendsOf(userId: Long = 3): List<String> =
        runBlocking { withTimeout(5.seconds) { friendDao.observeUserFriends(userId).first() } }
            .map { it.username }

    fun givenCacheTimestamp(millis: Long) {
        settings.putLong(ContactCacheImpl.LAST_MODIFIED_DATE, millis)
    }

    fun cacheTimestamp(): Long? =
        settings.takeIf { it.hasKey(ContactCacheImpl.LAST_MODIFIED_DATE) }
            ?.getLong(ContactCacheImpl.LAST_MODIFIED_DATE, 0L)

    fun close() {
        ktorClient.close()
        driver.close()
    }

    private object FixedTimeProvider : TimeProvider {
        override fun getTimeMillis(): Long = 1_700_000_000_000L
    }

    private companion object {
        const val CALL_CHANNEL_ID = "CALL_CHANNEL_ID"
    }
}
