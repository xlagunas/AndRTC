package cat.xlagunas.user.core

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isTrue
import cat.xlagunas.core.persistence.db.UserEntity
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.NavigationCall
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.user.profile.LogoutState
import cat.xlagunas.user.profile.ProfileUserState
import kotlinx.coroutines.test.runTest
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
    fun givenLoggedInUser_whenProfileOpened_thenShowsUser() =
        runTest {
            // Room emits synchronously under the test dispatchers, so StateFlow conflates the initial Loading.
            val viewModel = harness.profileViewModel()
            assertThat(viewModel.user.value).isEqualTo(ProfileUserState.Loading)
            viewModel.user.test {
                val loaded = awaitItem()
                assertThat(loaded).isInstanceOf(ProfileUserState.Loaded::class)
                loaded as ProfileUserState.Loaded
                assertThat(loaded.user.username).isEqualTo("anna")
                assertThat(loaded.user.email).isEqualTo("anna@example.com")
            }
        }

    @Test
    fun givenUserFlowFails_whenObserving_thenStateStaysLoading() =
        runTest {
            val viewModel = harness.profileViewModel()
            harness.database.close()

            viewModel.user.test {
                assertThat(awaitItem()).isEqualTo(ProfileUserState.Loading)
                expectNoEvents()
            }
        }

    @Test
    fun givenLoggedInUser_whenLogout_thenSessionClearedAndNavigatesToLogin() =
        runTest {
            val viewModel = harness.profileViewModel()
            viewModel.logoutState.test {
                assertThat(awaitItem()).isEqualTo(LogoutState.Idle)

                viewModel.logout()

                assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToLogin)
                assertThat(awaitItem()).isEqualTo(LogoutState.InProgress)
                expectNoEvents()
            }
            assertThat(harness.dataStore.isAuthTokenAvailable()).isFalse()
            assertThat(harness.dataStore.getCurrentUserId()).isEqualTo(-1L)
            assertThat(harness.database.userDao().loadAllByUserId(3)).isEmpty()
            assertThat(harness.pushTokenProvider.invalidations).isEqualTo(1)
            assertThat(backend.requests).isEmpty()
        }

    @Test
    fun givenStoredPreferences_whenLogout_thenEveryStoredPreferenceIsCleared() =
        runTest {
            harness.settings.putLong("LAST_MODIFIED_DATE", 1_000L)
            harness.settings.putBoolean("pushTokenRegistered", true)
            val viewModel = harness.profileViewModel()
            viewModel.logoutState.test {
                assertThat(awaitItem()).isEqualTo(LogoutState.Idle)

                viewModel.logout()

                assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToLogin)
                assertThat(awaitItem()).isEqualTo(LogoutState.InProgress)
                expectNoEvents()
            }
            assertThat(harness.settings.hasKey("LAST_MODIFIED_DATE")).isFalse()
            assertThat(harness.settings.hasKey("pushTokenRegistered")).isFalse()
        }

    @Test
    fun givenTokenInvalidationFails_whenLogout_thenErrorAndSessionKept() =
        runTest {
            harness.pushTokenProvider.failure = IOException("Firebase unavailable")
            val viewModel = harness.profileViewModel()
            viewModel.logoutState.test {
                assertThat(awaitItem()).isEqualTo(LogoutState.Idle)

                viewModel.logout()

                assertThat(awaitItem()).isEqualTo(LogoutState.InProgress)
                assertThat(awaitItem()).isEqualTo(LogoutState.Error)
            }
            assertThat(harness.navigator.calls.values).isEmpty()
            // Pins current behaviour, see #165 (logout is blocked by a Firebase failure)
            assertThat(harness.dataStore.isAuthTokenAvailable()).isTrue()
            assertThat(harness.dataStore.getCurrentUserId()).isEqualTo(3L)
            assertThat(harness.database.userDao().loadAllByUserId(3).map { it.username }).containsExactly("anna")
        }

    @Test
    fun givenLogoutError_whenErrorShown_thenIdle() =
        runTest {
            harness.pushTokenProvider.failure = IOException("Firebase unavailable")
            val viewModel = harness.profileViewModel()
            viewModel.logoutState.test {
                assertThat(awaitItem()).isEqualTo(LogoutState.Idle)
                viewModel.logout()
                assertThat(awaitItem()).isEqualTo(LogoutState.InProgress)
                assertThat(awaitItem()).isEqualTo(LogoutState.Error)

                viewModel.onLogoutErrorShown()

                assertThat(awaitItem()).isEqualTo(LogoutState.Idle)
            }
        }

    @Test
    fun givenProfileShown_whenUserUpdated_thenShowsUpdatedUser() =
        runTest {
            // Room emits synchronously under the test dispatchers, so StateFlow conflates the initial Loading.
            val viewModel = harness.profileViewModel()
            assertThat(viewModel.user.value).isEqualTo(ProfileUserState.Loading)
            viewModel.user.test {
                val first = awaitItem() as ProfileUserState.Loaded
                assertThat(first.user.firstName).isEqualTo("Anna")

                harness.database.userDao().deleteData()
                harness.database.userDao().insert(UserEntity(3, "anna", "Annie", "Puig", "anna@example.com", null))

                val updated = awaitItem() as ProfileUserState.Loaded
                assertThat(updated.user.firstName).isEqualTo("Annie")
                assertThat(updated.user.username).isEqualTo("anna")
            }
        }

    @Test
    fun givenDatabaseClosed_whenLogout_thenErrorAndNoNavigation() =
        runTest {
            val viewModel = harness.profileViewModel()
            viewModel.logoutState.test {
                assertThat(awaitItem()).isEqualTo(LogoutState.Idle)
                harness.database.close()

                viewModel.logout()

                assertThat(awaitItem()).isEqualTo(LogoutState.InProgress)
                assertThat(awaitItem()).isEqualTo(LogoutState.Error)
            }
            assertThat(harness.navigator.calls.values).isEmpty()
            assertThat(harness.pushTokenProvider.invalidations).isEqualTo(1)
        }

    @Test
    fun givenLogoutFailed_whenRetrySucceeds_thenNavigatesToLoginOnce() =
        runTest {
            harness.pushTokenProvider.failure = IOException("Firebase unavailable")
            val viewModel = harness.profileViewModel()
            viewModel.logoutState.test {
                assertThat(awaitItem()).isEqualTo(LogoutState.Idle)
                viewModel.logout()
                assertThat(awaitItem()).isEqualTo(LogoutState.InProgress)
                assertThat(awaitItem()).isEqualTo(LogoutState.Error)

                harness.pushTokenProvider.failure = null
                viewModel.logout()

                assertThat(awaitItem()).isEqualTo(LogoutState.InProgress)
            }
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
