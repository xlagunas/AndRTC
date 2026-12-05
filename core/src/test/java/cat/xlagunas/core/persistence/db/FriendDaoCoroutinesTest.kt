package cat.xlagunas.core.persistence.db

import androidx.room.Room
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import kotlinx.coroutines.runBlocking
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

    @Before
    fun setUp() {
        database =
            Room.inMemoryDatabaseBuilder(
                RuntimeEnvironment.getApplication(),
                VivDatabase::class.java,
            ).allowMainThreadQueries().build()
        friendDao = database.friendDao()
        userDao = database.userDao()
        runBlocking {
            userDao.insert(userOne)
            userDao.insert(userTwo)
        }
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
}
