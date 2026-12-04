package cat.xlagunas.core.persistence.db

import androidx.room.Room
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class FriendDaoCoroutinesTest {
    private lateinit var database: VivDatabase
    private lateinit var friendDao: FriendDao
    private lateinit var userDao: UserDao

    private val userOne = UserEntity(1, "userOne", "One", "User", "one@email.com", null)
    private val userTwo = UserEntity(2, "userTwo", "Two", "User", "two@email.com", null)

    private val friend = FriendEntity(100, 1, "friendUser", "Friend", "friend@email.com", "", "ACCEPTED")
    private val otherFriend = FriendEntity(101, 2, "otherFriend", "Other", "other@email.com", "", "ACCEPTED")
    private val requested = FriendEntity(102, 1, "requestedUser", "Requested", "requested@email.com", "", "REQUESTED")
    private val blocked = FriendEntity(103, 1, "blockedUser", "Blocked", "blocked@email.com", "", "BLOCKED")

    @Before
    fun setUp() {
        database =
            Room.inMemoryDatabaseBuilder(
                RuntimeEnvironment.getApplication(),
                VivDatabase::class.java,
            ).allowMainThreadQueries().build()
        friendDao = database.friendDao()
        userDao = database.userDao()
        userDao.insert(userOne)
        userDao.insert(userTwo)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun givenNoFriends_whenObservingUserFriendsAndInsertingOne_thenEmitsEmptyThenFriend() =
        runTest {
            friendDao.observeUserFriends(1).test {
                assertThat(awaitItem()).isEmpty()
                friendDao.insert(friend)
                assertThat(awaitItem()).containsExactly(friend)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun givenFriendsOfTwoUsers_whenObservingUserFriends_thenEmitsOnlyThatUsersFriends() =
        runTest {
            friendDao.insert(friend)
            friendDao.insert(otherFriend)

            friendDao.observeUserFriends(1).test {
                assertThat(awaitItem()).containsExactly(friend)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun givenFriend_whenObservingUserFriendsAndDeletingIt_thenEmitsFriendThenEmpty() =
        runTest {
            friendDao.insert(friend)

            friendDao.observeUserFriends(1).test {
                assertThat(awaitItem()).containsExactly(friend)
                friendDao.delete(friend)
                assertThat(awaitItem()).isEmpty()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun givenRequestedFriend_whenObservingAcceptedAndUpdatingStatus_thenEmitsEmptyThenFriend() =
        runTest {
            friendDao.insert(requested)

            friendDao.observeUserFriendsWithRelationship(1, "ACCEPTED").test {
                assertThat(awaitItem()).isEmpty()
                friendDao.update(1, requested.friendId, "ACCEPTED")
                assertThat(awaitItem()).containsExactly(requested.copy(relationShipStatus = "ACCEPTED"))
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun givenFriendsWithThreeStatuses_whenObservingExceptTwoStatuses_thenEmitsOnlyTheThird() =
        runTest {
            friendDao.insert(friend)
            friendDao.insert(requested)
            friendDao.insert(blocked)

            friendDao.observeUserFriendsExceptRelationship(1, "REQUESTED", "BLOCKED").test {
                assertThat(awaitItem()).containsExactly(friend)
                friendDao.update(1, friend.friendId, "BLOCKED")
                assertThat(awaitItem()).isEmpty()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun givenFriends_whenObservingContactsMatchingPatternAndInsertingMatch_thenEmitsMatchesOnly() =
        runTest {
            val ann = FriendEntity(200, 1, "ann_user", "Ann", "ann@email.com", "", "ACCEPTED")
            val bob = FriendEntity(201, 1, "bob", "Bob", "bob@email.com", "", "ACCEPTED")
            val joanna = FriendEntity(202, 2, "joanna", "Joanna", "joanna@email.com", "", "ACCEPTED")
            friendDao.insert(ann)
            friendDao.insert(bob)

            friendDao.observeContactsMatching("%ann%").test {
                assertThat(awaitItem()).containsExactly(ann)
                friendDao.insert(joanna)
                assertThat(awaitItem()).containsExactlyInAnyOrder(ann, joanna)
                cancelAndIgnoreRemainingEvents()
            }
        }
}
