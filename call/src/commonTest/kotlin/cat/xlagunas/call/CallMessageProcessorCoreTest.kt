package cat.xlagunas.call

import assertk.assertThat
import assertk.assertions.containsExactly
import cat.xlagunas.core.persistence.db.FriendDao
import cat.xlagunas.core.persistence.db.FriendEntity
import cat.xlagunas.core.persistence.db.UserDao
import cat.xlagunas.core.persistence.db.UserEntity
import cat.xlagunas.core.persistence.db.createVivDatabase
import cat.xlagunas.core.push.CallMessage
import cat.xlagunas.core.push.MessageType
import cat.xlagunas.test.db.inMemoryDriver
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.http.fixture
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test

/** What an incoming-call push shows, whatever the platform. The Android notification has its own test. */
class CallMessageProcessorCoreTest {
    private data class ShownCall(val callId: String, val caller: FriendEntity?)

    private class FakeIncomingCallNotifier : IncomingCallNotifier {
        val shown = mutableListOf<ShownCall>()

        override suspend fun showIncomingCall(
            callId: String,
            caller: FriendEntity?,
        ) {
            shown += ShownCall(callId, caller)
        }
    }

    private val rule = CoreTestRule()
    private val driver = inMemoryDriver()
    private val database = createVivDatabase(driver)
    private val friendDao = FriendDao(database, rule.dispatchers)
    private val notifier = FakeIncomingCallNotifier()
    private val processor = CallMessageProcessor(notifier, rule.testScope, friendDao)
    private val bob = FriendEntity(2, 3, "bob", "Bob Builder", "bob@example.com", "", "ACCEPTED")

    @AfterTest
    fun tearDown() {
        driver.close()
    }

    @Test
    fun givenPushFromAFriend_whenProcessed_thenShowsTheRoomAndTheCaller() =
        coreTest {
            givenBobIsAFriend()

            process(fixture("push/incoming_call_params.json"))

            assertThat(notifier.shown).containsExactly(ShownCall("room-1", bob))
        }

    @Test
    fun givenSenderThatIsNotAFriend_whenProcessed_thenShowsTheCallWithoutCaller() =
        coreTest {
            givenBobIsAFriend()

            process("""{"content":{"callId":"room-1"},"senderId":99}""")

            assertThat(notifier.shown).containsExactly(ShownCall("room-1", null))
        }

    @Test
    fun givenMissingOrInvalidSender_whenProcessed_thenShowsTheCallWithoutCaller() =
        coreTest {
            givenBobIsAFriend()

            process("""{"content":{"callId":"room-1"}}""")
            process("""{"content":{"callId":"room-2"},"senderId":"x"}""")
            process("""{"content":{"callId":"room-3"},"senderId":{"a":1}}""")

            assertThat(notifier.shown)
                .containsExactly(ShownCall("room-1", null), ShownCall("room-2", null), ShownCall("room-3", null))
        }

    @Test
    fun givenFailingLookup_whenProcessed_thenShowsTheCallWithoutCaller() =
        coreTest {
            driver.execute(null, "DROP TABLE friend", 0)

            process("""{"content":{"callId":"room-1"},"senderId":2}""")

            assertThat(notifier.shown).containsExactly(ShownCall("room-1", null))
        }

    @Test
    fun givenPushWithoutARoom_whenProcessed_thenIgnoredAndLaterCallsStillShown() =
        coreTest {
            val malformed = listOf("not json", "[]", "{}", """{"content":"x"}""", """{"content":{}}""", """{"content":{"callId":null}}""")

            malformed.forEach { process(it) }
            process("""{"content":{"callId":"room-1"}}""")

            assertThat(notifier.shown).containsExactly(ShownCall("room-1", null))
        }

    private fun process(params: String) = processor.processMessage(CallMessage(MessageType.CREATE_CALL, params))

    private suspend fun givenBobIsAFriend() {
        UserDao(database, rule.dispatchers).insert(UserEntity(3, "anna", "Anna", "Puig", "anna@example.com", null))
        friendDao.insert(bob)
    }

    private fun coreTest(body: suspend TestScope.() -> Unit) = rule.wrap { runTest(rule.testDispatcher) { body() } }
}
