package cat.xlagunas.user.core

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import cat.xlagunas.core.persistence.db.UserEntity
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.NavigationCall
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.user.profile.LogoutState
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
class ProfileCoreTest {
    @get:Rule
    val rule = CoreTestRule()

    @get:Rule
    val backend = FakeBackend()

    private lateinit var harness: UserCoreHarness

    @Before
    fun setUp() {
        harness = UserCoreHarness(backend, rule)
        harness.givenLoggedInUser()
    }

    @After
    fun tearDown() {
        harness.close()
    }

    @Test
    fun givenLoggedInUser_whenProfileOpened_thenShowsUser() {
        val users = harness.record(harness.profileViewModel().user)

        assertThat(users.awaitValue { it.username == "anna" }.email).isEqualTo("anna@example.com")
    }

    @Test
    fun givenLoggedInUser_whenLogout_thenSessionClearedAndNavigatesToLogin() {
        val viewModel = harness.profileViewModel()
        val states = harness.record(viewModel.logoutState)

        viewModel.logout()

        assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToLogin)
        assertThat(states.values).containsExactly(LogoutState.Idle, LogoutState.InProgress)
        assertThat(harness.dataStore.isAuthTokenAvailable()).isFalse()
        assertThat(harness.dataStore.getCurrentUserId()).isEqualTo(-1L)
        assertThat(harness.database.userDao().loadAllByUserId(3)).isEmpty()
        assertThat(harness.pushTokenProvider.invalidations).isEqualTo(1)
        assertThat(backend.requests).isEmpty()
    }

    @Test
    fun givenTokenInvalidationFails_whenLogout_thenErrorAndSessionKept() {
        harness.pushTokenProvider.failure = IOException("Firebase unavailable")
        val viewModel = harness.profileViewModel()
        val states = harness.record(viewModel.logoutState)

        viewModel.logout()

        assertThat(states.awaitCount(3)).containsExactly(LogoutState.Idle, LogoutState.InProgress, LogoutState.Error)
        assertThat(harness.navigator.calls.values).isEmpty()
        // Pins current behaviour, see #165 (logout is blocked by a Firebase failure)
        assertThat(harness.dataStore.isAuthTokenAvailable()).isTrue()
        assertThat(harness.dataStore.getCurrentUserId()).isEqualTo(3L)
        assertThat(harness.database.userDao().loadAllByUserId(3).map { it.username }).containsExactly("anna")
    }

    @Test
    fun givenLogoutError_whenErrorShown_thenIdle() {
        harness.pushTokenProvider.failure = IOException("Firebase unavailable")
        val viewModel = harness.profileViewModel()
        val states = harness.record(viewModel.logoutState)
        viewModel.logout()
        states.awaitCount(3)

        viewModel.onLogoutErrorShown()

        assertThat(states.values.last()).isEqualTo(LogoutState.Idle)
    }

    @Test
    fun givenProfileShown_whenUserUpdated_thenShowsUpdatedUser() {
        val users = harness.record(harness.profileViewModel().user)
        users.awaitValue { it.username == "anna" }

        harness.database.userDao().deleteData()
        harness.database.userDao().insert(UserEntity(3, "anna", "Annie", "Puig", "anna@example.com", null))

        assertThat(users.awaitValue { it.firstName == "Annie" }.username).isEqualTo("anna")
    }

    @Test
    fun givenDatabaseClosed_whenLogout_thenErrorAndNoNavigation() {
        val viewModel = harness.profileViewModel()
        val states = harness.record(viewModel.logoutState)
        harness.database.close()

        viewModel.logout()

        assertThat(states.awaitCount(3)).containsExactly(LogoutState.Idle, LogoutState.InProgress, LogoutState.Error)
        assertThat(harness.navigator.calls.values).isEmpty()
        assertThat(harness.pushTokenProvider.invalidations).isEqualTo(1)
    }

    @Test
    fun givenLogoutFailed_whenRetrySucceeds_thenNavigatesToLoginOnce() {
        harness.pushTokenProvider.failure = IOException("Firebase unavailable")
        val viewModel = harness.profileViewModel()
        val states = harness.record(viewModel.logoutState)
        viewModel.logout()
        states.awaitValue { it == LogoutState.Error }

        harness.pushTokenProvider.failure = null
        viewModel.logout()

        assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToLogin)
        // Logout makes no HTTP call: its work runs inline on the unconfined test dispatchers and is
        // complete when navigateToLogin() is recorded, so asserting "once" right away is safe.
        assertThat(harness.navigator.calls.values).hasSize(1)
    }

    @Test
    fun givenLogoutInProgress_whenLogoutAgain_thenSingleInvalidation() {
        val gate = CountDownLatch(1)
        harness.pushTokenProvider.invalidationGate = gate
        val viewModel = harness.profileViewModel()
        // The first logout blocks inside invalidatePushToken, so it runs off the test thread.
        val first = thread { viewModel.logout() }
        harness.pushTokenProvider.invalidationStarted.awaitCount(1)

        viewModel.logout()
        gate.countDown()
        first.join()

        assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToLogin)
        assertThat(harness.pushTokenProvider.invalidations).isEqualTo(1)
    }
}
