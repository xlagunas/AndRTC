package cat.xlagunas.viv.dagger

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isSameInstanceAs
import cat.xlagunas.core.persistence.db.FriendEntity
import cat.xlagunas.core.persistence.db.UserEntity
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.time.Duration.Companion.seconds

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ApplicationComponentScopeTest {
    private lateinit var component: ApplicationComponent

    @Before
    fun setUp() {
        component =
            createGraphFactory<ApplicationComponent.Factory>()
                .create(ApplicationProvider.getApplicationContext())
    }

    @After
    fun tearDown() {
        component.sqlDriver().close()
    }

    @Test
    fun givenComponent_whenDatabaseRequestedTwice_thenSameInstance() {
        assertThat(component.vivDatabase()).isSameInstanceAs(component.vivDatabase())
    }

    @Test
    fun givenComponent_whenAuthDataStoreRequestedTwice_thenSameInstance() {
        assertThat(component.authTokenDataStore()).isSameInstanceAs(component.authTokenDataStore())
    }

    @Test
    fun givenDaoFromComponent_whenInsertingThroughAnotherInjection_thenObserverSeesIt() =
        runTest {
            component.friendDao().observeUserFriends(USER_ID).test(timeout = 10.seconds) {
                awaitItem()

                withContext(Dispatchers.IO) {
                    component.userDao().insert(user())
                    component.friendDao().insert(friend())
                }

                var friendIds = awaitItem().map { it.friendId }
                while (FRIEND_ID !in friendIds) {
                    friendIds = awaitItem().map { it.friendId }
                }
                assertThat(friendIds).contains(FRIEND_ID)
                cancelAndIgnoreRemainingEvents()
            }
        }

    private fun user() =
        UserEntity(
            id = USER_ID,
            username = "anna",
            firstName = "Anna",
            lastName = "Puig",
            email = "anna@example.com",
            imageUrl = null,
        )

    private fun friend() =
        FriendEntity(
            friendId = FRIEND_ID,
            userId = USER_ID,
            username = "bernat",
            name = "Bernat",
            email = "bernat@example.com",
            imageUrl = "",
            relationShipStatus = "ACCEPTED",
        )

    private companion object {
        const val USER_ID = 1L
        const val FRIEND_ID = 10L
    }
}
