package cat.xlagunas.core.persistence.db

import androidx.room.Room
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class UserDaoCoroutinesTest {
    private lateinit var database: VivDatabase
    private lateinit var userDao: UserDao

    private val user = UserEntity(10, "fakeUser", "Name", "Surname", "email@email.com", null)
    private val otherUser = UserEntity(11, "otherUser", "Other", "Person", "other@email.com", null)

    @Before
    fun setUp() {
        database =
            Room.inMemoryDatabaseBuilder(
                RuntimeEnvironment.getApplication(),
                VivDatabase::class.java,
            ).allowMainThreadQueries().build()
        userDao = database.userDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun givenEmptyTable_whenObservingUserCount_thenEmitsZeroThenOneAfterInsertThenZeroAfterDelete() =
        runTest {
            userDao.observeUserCount().test {
                assertThat(awaitItem()).isEqualTo(0)
                userDao.insert(user)
                assertThat(awaitItem()).isEqualTo(1)
                userDao.delete(user)
                assertThat(awaitItem()).isEqualTo(0)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun givenStoredUser_whenFindingUser_thenReturnsIt() =
        runTest {
            userDao.insert(user)

            assertThat(userDao.findUser()).isEqualTo(user)
        }

    @Test
    fun givenEmptyTable_whenFindingUser_thenReturnsNull() =
        runTest {
            assertThat(userDao.findUser()).isNull()
        }

    @Test
    fun givenEmptyTable_whenObservingUser_thenEmitsNullThenInsertedUser() =
        runTest {
            userDao.observeUser().test {
                assertThat(awaitItem()).isNull()
                userDao.insert(user)
                assertThat(awaitItem()).isEqualTo(user)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun givenStoredUser_whenObservingUserAndDeletingIt_thenEmitsUserThenNull() =
        runTest {
            userDao.insert(user)

            userDao.observeUser().test {
                assertThat(awaitItem()).isEqualTo(user)
                userDao.delete(user)
                assertThat(awaitItem()).isNull()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun givenOneUser_whenObservingAllUsersAndInsertingAnother_thenEmitsOneThenBoth() =
        runTest {
            userDao.insert(user)

            userDao.observeAllUsers().test {
                assertThat(awaitItem()).containsExactly(user)
                userDao.insert(otherUser)
                assertThat(awaitItem()).containsExactlyInAnyOrder(user, otherUser)
                cancelAndIgnoreRemainingEvents()
            }
        }
}
