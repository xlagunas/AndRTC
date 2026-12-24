package cat.xlagunas.core.persistence.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.turbine.test
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import cat.xlagunas.core.persistence.sql.VivDatabase
import cat.xlagunas.core.scheduler.CoroutineDispatchers
import cat.xlagunas.test.db.inMemoryDriver
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UserDaoTest {
    private val driver: SqlDriver = inMemoryDriver()
    private val db = VivDatabase(driver)

    @AfterTest
    fun tearDown() {
        driver.close()
    }

    private fun TestScope.dispatchers(): CoroutineDispatchers {
        val d = UnconfinedTestDispatcher(testScheduler)
        return CoroutineDispatchers(d, d, d)
    }

    private fun TestScope.userDao() = UserDao(db, dispatchers())

    private fun TestScope.friendDao() = FriendDao(db, dispatchers())

    private fun user(id: Long) = UserEntity(id, "user$id", "Name$id", "Surname", "user$id@email.com", null)

    @Test
    fun givenEmptyTable_whenObservingUserCountAndInsertingThenDeletingData_thenEmitsZeroOneZero() =
        runTest {
            val userDao = userDao()
            userDao.observeUserCount().test {
                assertThat(awaitItem()).isEqualTo(0)
                userDao.insert(user(10))
                assertThat(awaitItem()).isEqualTo(1)
                userDao.deleteData()
                assertThat(awaitItem()).isEqualTo(0)
                expectNoEvents()
            }
        }

    @Test
    fun givenStoredUser_whenFindingUser_thenReturnsIt() =
        runTest {
            val userDao = userDao()
            userDao.insert(user(10))

            assertThat(userDao.findUser()).isEqualTo(user(10))
        }

    @Test
    fun givenEmptyTable_whenFindingUser_thenReturnsNull() =
        runTest {
            assertThat(userDao().findUser()).isNull()
        }

    @Test
    fun givenEmptyTable_whenObservingUserAndInserting_thenEmitsNullThenUser() =
        runTest {
            val userDao = userDao()
            userDao.observeUser().test {
                assertThat(awaitItem()).isNull()
                userDao.insert(user(10))
                assertThat(awaitItem()).isEqualTo(user(10))
                expectNoEvents()
            }
        }

    @Test
    fun givenStoredUser_whenObservingUserAndDeletingData_thenEmitsUserThenNull() =
        runTest {
            val userDao = userDao()
            userDao.insert(user(10))

            userDao.observeUser().test {
                assertThat(awaitItem()).isEqualTo(user(10))
                userDao.deleteData()
                assertThat(awaitItem()).isNull()
                expectNoEvents()
            }
        }

    @Test
    fun givenTwoUsers_whenLoadingByIds_thenReturnsOnlyRequested() =
        runTest {
            val userDao = userDao()
            userDao.insert(user(10))
            userDao.insert(user(11))

            assertThat(userDao.loadAllByUserId(10)).isEqualTo(listOf(user(10)))
            assertThat(userDao.loadAllByUserId(10, 11)).containsExactlyInAnyOrder(user(10), user(11))
            assertThat(userDao.loadAllByUserId(99)).isEmpty()
        }

    @Test
    fun givenStoredUser_whenInsertingSameId_thenFailsAndKeepsOriginal() =
        runTest {
            val userDao = userDao()
            userDao.insert(user(10))

            assertFailure { userDao.insert(user(10).copy(firstName = "Other")) }

            assertThat(userDao.findUser()?.firstName).isEqualTo(user(10).firstName)
        }

    @Test
    fun givenExistingUser_whenReplace_thenOneRowWithNewValues() =
        runTest {
            val userDao = userDao()
            val friendDao = friendDao()
            userDao.insert(user(10))
            friendDao.insert(FriendEntity(100, 10, "friend100", "Friend", "f100@email.com", "", "ACCEPTED"))

            userDao.replace(user(10).copy(firstName = "Other", imageUrl = "https://p/a"))

            assertThat(userDao.findUser()).isEqualTo(user(10).copy(firstName = "Other", imageUrl = "https://p/a"))
            userDao.observeUserCount().test { assertThat(awaitItem()).isEqualTo(1) }
            assertThat(
                friendDao.observeUserFriends(10).first(),
            ).isEqualTo(listOf(FriendEntity(100, 10, "friend100", "Friend", "f100@email.com", "", "ACCEPTED")))
        }

    @Test
    fun givenUserWithFriends_whenClearingAll_thenBothTablesEmpty() =
        runTest {
            val userDao = userDao()
            val friendDao = friendDao()
            userDao.insert(user(10))
            friendDao.insert(FriendEntity(100, 10, "friend100", "Friend", "f100@email.com", "", "ACCEPTED"))
            friendDao.insert(FriendEntity(101, 10, "friend101", "Friend", "f101@email.com", "", "ACCEPTED"))

            userDao.clearAll()

            assertThat(userDao.findUser()).isNull()
            assertThat(friendDao.observeUserFriends(10).first()).isEmpty()
        }
}
