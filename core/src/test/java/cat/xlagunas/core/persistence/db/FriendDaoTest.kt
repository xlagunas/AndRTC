package cat.xlagunas.core.persistence.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.turbine.test
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import assertk.assertions.messageContains
import assertk.assertions.prop
import assertk.assertions.single
import cat.xlagunas.core.persistence.sql.VivDatabase
import cat.xlagunas.core.scheduler.CoroutineDispatchers
import cat.xlagunas.test.db.jdbcInMemoryDriver
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FriendDaoTest {
    private val driver: SqlDriver = jdbcInMemoryDriver()
    private val db = VivDatabase(driver)

    @AfterTest
    fun tearDown() {
        driver.close()
    }

    private fun friend(
        friendId: Long,
        userId: Long,
        status: String = "ACCEPTED",
    ) = FriendEntity(friendId, userId, "friend$friendId", "Friend $friendId", "friend$friendId@email.com", "", status)

    /** Builds the DAOs on the test scheduler and stores users 1 and 2. */
    private suspend fun TestScope.friendDao(): FriendDao {
        val d = UnconfinedTestDispatcher(testScheduler)
        val dispatchers = CoroutineDispatchers(d, d, d)
        val userDao = UserDao(db, dispatchers)
        userDao.insert(UserEntity(1, "userOne", "One", "User", "one@email.com", null))
        userDao.insert(UserEntity(2, "userTwo", "Two", "User", "two@email.com", null))
        return FriendDao(db, dispatchers)
    }

    @Test
    fun givenNoFriends_whenObservingUserFriendsAndInserting_thenEmitsEmptyThenFriend() =
        runTest {
            val friendDao = friendDao()

            friendDao.observeUserFriends(1).test {
                assertThat(awaitItem()).isEmpty()
                friendDao.insert(friend(10, 1))
                assertThat(awaitItem()).containsExactly(friend(10, 1))
                expectNoEvents()
            }
        }

    @Test
    fun givenFriendsOfTwoUsers_whenObservingUserFriends_thenEmitsOnlyThatUsersFriends() =
        runTest {
            val friendDao = friendDao()
            friendDao.insert(listOf(friend(10, 1), friend(20, 2)))

            friendDao.observeUserFriends(1).test {
                assertThat(awaitItem()).containsExactly(friend(10, 1))
                expectNoEvents()
            }
        }

    @Test
    fun givenStoredFriend_whenObservingAndDeleting_thenEmitsFriendThenEmpty() =
        runTest {
            val friendDao = friendDao()
            friendDao.insert(friend(10, 1))

            friendDao.observeUserFriends(1).test {
                assertThat(awaitItem()).containsExactly(friend(10, 1))
                friendDao.delete(friend(10, 1))
                assertThat(awaitItem()).isEmpty()
                expectNoEvents()
            }
        }

    @Test
    fun givenStoredFriend_whenInsertingSameIdWithNewStatus_thenReplacesRow() =
        runTest {
            val friendDao = friendDao()
            friendDao.insert(friend(10, 1, status = "REQUESTED"))

            friendDao.insert(friend(10, 1, status = "ACCEPTED"))

            assertThat(friendDao.observeUserFriends(1).first())
                .single()
                .prop(FriendEntity::relationShipStatus)
                .isEqualTo("ACCEPTED")
        }

    @Test
    fun givenFriendsOfTwoUsers_whenOverridingContactsOfOne_thenOldRowsReplacedAndOtherUserKept() =
        runTest {
            val friendDao = friendDao()
            friendDao.insert(listOf(friend(10, 1), friend(11, 1), friend(20, 2)))

            friendDao.overrideContacts(1, listOf(friend(12, 1)))

            assertThat(friendDao.observeUserFriends(1).first()).containsExactly(friend(12, 1))
            assertThat(friendDao.observeUserFriends(2).first()).containsExactly(friend(20, 2))
        }

    @Test
    fun givenStoredFriends_whenOverrideContactsViolatesForeignKey_thenOldRowsKept() =
        runTest {
            val friendDao = friendDao()
            friendDao.insert(friend(10, 1))

            assertFailure { friendDao.overrideContacts(1, listOf(friend(12, 1), friend(13, 99))) }
                .messageContains("FOREIGN KEY")

            assertThat(friendDao.observeUserFriends(1).first()).containsExactly(friend(10, 1))
        }

    @Test
    fun givenObservedFriends_whenOverridingContacts_thenEmitsOldThenNewOnly() =
        runTest {
            val friendDao = friendDao()
            friendDao.insert(friend(10, 1))

            friendDao.observeUserFriends(1).test {
                assertThat(awaitItem()).containsExactly(friend(10, 1))
                friendDao.overrideContacts(1, listOf(friend(11, 1), friend(12, 1)))
                assertThat(awaitItem()).containsExactly(friend(11, 1), friend(12, 1))
                expectNoEvents()
            }
        }

    @Test
    fun givenStoredFriend_whenFoundById_thenReturnsIt() =
        runTest {
            val friendDao = friendDao()
            friendDao.insert(listOf(friend(10, 1), friend(11, 1)))

            assertThat(friendDao.findFriend(10)).isEqualTo(friend(10, 1))
        }

    @Test
    fun givenUnknownId_whenFoundById_thenReturnsNull() =
        runTest {
            val friendDao = friendDao()
            friendDao.insert(friend(10, 1))

            assertThat(friendDao.findFriend(99)).isNull()
        }
}
