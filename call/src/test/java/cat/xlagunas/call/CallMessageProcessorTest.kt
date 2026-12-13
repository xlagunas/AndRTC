package cat.xlagunas.call

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import androidx.core.app.NotificationManagerCompat
import androidx.test.core.app.ApplicationProvider
import app.cash.sqldelight.db.SqlDriver
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import cat.xlagunas.core.call.RingingCall
import cat.xlagunas.core.navigation.ConferenceEntry
import cat.xlagunas.core.persistence.db.FriendDao
import cat.xlagunas.core.persistence.db.FriendEntity
import cat.xlagunas.core.persistence.db.UserDao
import cat.xlagunas.core.persistence.db.UserEntity
import cat.xlagunas.core.persistence.db.androidSqlDriver
import cat.xlagunas.core.persistence.db.createVivDatabase
import cat.xlagunas.core.push.CallMessage
import cat.xlagunas.core.push.MessageType
import cat.xlagunas.core.scheduler.CoroutineDispatchers
import cat.xlagunas.test.utils.http.fixture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class CallMessageProcessorTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val notificationManager = context.getSystemService(NotificationManager::class.java)
    private val scope = TestScope(StandardTestDispatcher())

    private val testDispatcher = StandardTestDispatcher(scope.testScheduler)
    private val dispatchers = CoroutineDispatchers(testDispatcher, testDispatcher, testDispatcher)
    private val driver: SqlDriver = androidSqlDriver(context, null)
    private val database = createVivDatabase(driver)
    private val friendDao = FriendDao(database, dispatchers)

    private lateinit var processor: CallMessageProcessor

    @Before
    fun setUp() {
        notificationManager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Calls", NotificationManager.IMPORTANCE_HIGH),
        )
        processor =
            CallMessageProcessor(
                context,
                NotificationManagerCompat.from(context),
                CHANNEL_ID,
                scope,
                friendDao,
            )
    }

    @After
    fun tearDown() {
        driver.close()
    }

    @Test
    fun givenCallMessage_whenProcessedAndScopeNotAdvanced_thenNoNotificationYet() {
        processor.processMessage(callMessage())

        assertThat(shadowOf(notificationManager).allNotifications).isEmpty()
    }

    @Test
    fun givenCallMessage_whenProcessed_thenWorkRunsInInjectedScope() {
        processor.processMessage(callMessage())

        assertThat(scope.coroutineContext.job.children.toList()).hasSize(1)
    }

    @Test
    fun givenCallMessage_whenProcessed_thenNotificationWithDeclineAndAnswerActions() {
        processor.processMessage(callMessage())

        scope.advanceUntilIdle()

        val notifications = shadowOf(notificationManager).allNotifications
        assertThat(notifications).hasSize(1)
        assertThat(notifications.single().actions.map { it.title.toString() })
            .containsExactly("Decline", "Answer")
    }

    @Test
    fun givenCallMessage_whenProcessed_thenAnswerTitleIsRed() {
        processor.processMessage(callMessage())

        scope.advanceUntilIdle()

        val title = shadowOf(notificationManager).allNotifications.single().answer().title as Spanned
        val spans = title.getSpans(0, title.length, ForegroundColorSpan::class.java)
        assertThat(spans.map { it.foregroundColor })
            .containsExactly(context.getColor(cat.xlagunas.core.R.color.viv_rec))
    }

    @Test
    fun givenCallMessage_whenProcessed_thenNotificationExpiresWithTheRinging() {
        processor.processMessage(callMessage())

        scope.advanceUntilIdle()

        val notification = shadowOf(notificationManager).allNotifications.single()
        assertThat(notification.timeoutAfter).isEqualTo(45_000L)
        assertThat(notification.timeoutAfter).isEqualTo(RingingCall.TIMEOUT.inWholeMilliseconds)
    }

    @Test
    fun givenShownNotification_whenDeclined_thenDismissedAndNothingStarted() {
        processor.processMessage(callMessage())
        scope.advanceUntilIdle()
        val decline = shadowOf(notificationManager).allNotifications.single().actions[0].actionIntent

        decline.send()
        shadowOf(Looper.getMainLooper()).idle()

        assertThat(shadowOf(notificationManager).allNotifications).isEmpty()
        assertThat(shadowOf(context as Application).nextStartedActivity).isNull()
    }

    @Test
    fun givenCallMessage_whenProcessed_thenDeclineIsAnImmutableBroadcastToTheReceiver() {
        processor.processMessage(callMessage())

        scope.advanceUntilIdle()

        val decline = shadowOf(shadowOf(notificationManager).allNotifications.single().actions[0].actionIntent)
        assertThat(decline.isBroadcastIntent).isTrue()
        assertThat(decline.requestCode).isEqualTo(1001)
        assertThat(decline.flags and PendingIntent.FLAG_IMMUTABLE).isEqualTo(PendingIntent.FLAG_IMMUTABLE)
        assertThat(decline.savedIntent.component?.className).isEqualTo(DeclineCallReceiver::class.java.name)
    }

    @Test
    fun givenSecondCallPush_whenProcessed_thenAnswerOpensNewestRoom() {
        processor.processMessage(callMessage())
        scope.advanceUntilIdle()

        processor.processMessage(CallMessage(MessageType.CREATE_CALL, """{"content":{"callId":"room-2"}}"""))
        scope.advanceUntilIdle()

        val answer = shadowOf(notificationManager).allNotifications.single().answer()
        assertThat(shadowOf(answer.actionIntent).savedIntent.data.toString())
            .isEqualTo("https://viv.xlagunas.dev/conference?roomId=room-2")
    }

    @Test
    fun givenCallMessage_whenProcessed_thenActionIntentIsImmutable() {
        processor.processMessage(callMessage())

        scope.advanceUntilIdle()

        val pendingIntent = shadowOf(notificationManager).allNotifications.single().answer().actionIntent
        assertThat(shadowOf(pendingIntent).flags and PendingIntent.FLAG_IMMUTABLE)
            .isEqualTo(PendingIntent.FLAG_IMMUTABLE)
        assertThat(shadowOf(pendingIntent).flags and PendingIntent.FLAG_ONE_SHOT)
            .isEqualTo(PendingIntent.FLAG_ONE_SHOT)
    }

    @Test
    fun givenCallMessage_whenProcessed_thenActionOpensConferenceDeepLink() {
        processor.processMessage(callMessage())

        scope.advanceUntilIdle()

        val pendingIntent = shadowOf(notificationManager).allNotifications.single().answer().actionIntent
        val savedIntent = shadowOf(pendingIntent).savedIntent
        assertThat(savedIntent.action).isEqualTo(Intent.ACTION_VIEW)
        assertThat(savedIntent.data.toString()).isEqualTo("https://viv.xlagunas.dev/conference?roomId=room-1")
    }

    @Test
    fun givenCallMessageWithExtraFields_whenProcessed_thenActionOpensConferenceDeepLink() {
        processor.processMessage(
            CallMessage(MessageType.CREATE_CALL, """{"content":{"callId":"room-1","from":"x"},"other":1}"""),
        )

        scope.advanceUntilIdle()

        val pendingIntent = shadowOf(notificationManager).allNotifications.single().answer().actionIntent
        val savedIntent = shadowOf(pendingIntent).savedIntent
        assertThat(savedIntent.action).isEqualTo(Intent.ACTION_VIEW)
        assertThat(savedIntent.data.toString()).isEqualTo("https://viv.xlagunas.dev/conference?roomId=room-1")
    }

    @Test
    fun givenCallMessageWithSenderId_whenProcessed_thenActionOpensConferenceDeepLink() {
        processor.processMessage(CallMessage(MessageType.CREATE_CALL, fixture("push/incoming_call_params.json")))

        scope.advanceUntilIdle()

        val pendingIntent = shadowOf(notificationManager).allNotifications.single().answer().actionIntent
        val savedIntent = shadowOf(pendingIntent).savedIntent
        assertThat(savedIntent.action).isEqualTo(Intent.ACTION_VIEW)
        assertThat(savedIntent.data.toString()).isEqualTo("https://viv.xlagunas.dev/conference?roomId=room-1")
    }

    @Test
    fun givenCallMessage_whenProcessed_thenActionOpensTheInAppConferenceEntry() {
        processor.processMessage(callMessage())

        scope.advanceUntilIdle()

        val pendingIntent = shadowOf(notificationManager).allNotifications.single().answer().actionIntent
        val component = shadowOf(pendingIntent).savedIntent.component
        assertThat(component?.packageName).isEqualTo(context.packageName)
        assertThat(component?.className).isEqualTo(ConferenceEntry.IN_APP_ENTRY_CLASS)
    }

    @Test
    fun givenSenderIdOfFriend_whenProcessed_thenNotificationShowsCaller() {
        givenFriend(id = 2, username = "bob", name = "Bob Builder")

        val notification = process(senderId = "2")

        assertThat(notification.title()).isEqualTo("Bob Builder")
        assertThat(notification.text()).isEqualTo(context.getString(R.string.notification_incoming_call))
        assertThat(notification.getLargeIcon()).isNotNull()
        assertThat(notification.smallIcon.resId).isEqualTo(R.drawable.ic_notification_viv)
        assertThat(notification.category).isEqualTo(Notification.CATEGORY_CALL)
        assertThat(notification.color).isEqualTo(context.getColor(cat.xlagunas.core.R.color.viv_rec))
        assertThat(shadowOf(notificationManager).getNotification(RingingCall.NOTIFICATION_ID)).isNotNull()
        assertOpensRoom(notification)
    }

    @Test
    fun givenNoSenderId_whenProcessed_thenNotificationWithoutCaller() {
        givenFriend(id = 2, username = "bob", name = "Bob Builder")

        assertFallback(process(senderId = null))
    }

    @Test
    fun givenUnknownSenderId_whenProcessed_thenNotificationWithoutCaller() {
        givenFriend(id = 2, username = "bob", name = "Bob Builder")

        assertFallback(process(senderId = "99"))
    }

    @Test
    fun givenObjectSenderId_whenProcessed_thenNotificationWithoutCaller() {
        assertFallback(process(senderId = """{"a":1}"""))
    }

    @Test
    fun givenNonNumericSenderId_whenProcessed_thenNotificationWithoutCaller() {
        assertFallback(process(senderId = "\"x\""))
    }

    @Test
    fun givenFailingLookup_whenProcessed_thenNotificationWithoutCaller() {
        driver.execute(null, "DROP TABLE friend", 0)

        assertFallback(process(senderId = "2"))
    }

    @Test
    fun givenFriendWithBlankName_whenProcessed_thenTitleIsUsername() {
        givenFriend(id = 2, username = "bob", name = "  ")

        assertThat(process(senderId = "2").title()).isEqualTo("bob")
    }

    private fun givenFriend(
        id: Long,
        username: String,
        name: String,
    ) = runBlocking {
        // runBlocking cannot drive the test dispatcher, so seed through unconfined DAOs.
        val seeding = CoroutineDispatchers(Dispatchers.Unconfined, Dispatchers.Unconfined, Dispatchers.Unconfined)
        UserDao(database, seeding).insert(UserEntity(3, "anna", "Anna", "Puig", "anna@example.com", null))
        FriendDao(database, seeding).insert(
            FriendEntity(id, 3, username, name, "$username@example.com", "", "ACCEPTED"),
        )
    }

    private fun process(senderId: String?): Notification {
        val sender = senderId?.let { ""","senderId":$it""" }.orEmpty()
        processor.processMessage(
            CallMessage(MessageType.CREATE_CALL, """{"content":{"callId":"room-1","date":1765584000000}$sender}"""),
        )
        scope.advanceUntilIdle()
        return shadowOf(notificationManager).allNotifications.single()
    }

    private fun assertFallback(notification: Notification) {
        assertThat(notification.title()).isEqualTo(context.getString(R.string.notification_incoming_call))
        assertThat(notification.text()).isNull()
        assertThat(notification.getLargeIcon()).isNull()
        assertOpensRoom(notification)
    }

    private fun assertOpensRoom(notification: Notification) {
        val savedIntent = shadowOf(notification.answer().actionIntent).savedIntent
        assertThat(savedIntent.data.toString()).isEqualTo("https://viv.xlagunas.dev/conference?roomId=room-1")
    }

    private fun Notification.answer(): Notification.Action = actions.single { it.title.toString() == "Answer" }

    private fun Notification.title(): String? = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()

    private fun Notification.text(): String? = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()

    private fun callMessage() = CallMessage(MessageType.CREATE_CALL, """{"content":{"callId":"room-1"}}""")

    private companion object {
        const val CHANNEL_ID = "test-channel"
    }
}
