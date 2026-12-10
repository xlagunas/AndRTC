package cat.xlagunas.viv.home

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.LogRecorder
import cat.xlagunas.test.utils.NavigationCall
import cat.xlagunas.test.utils.http.FakeBackend
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class MainCoreTest {
    @get:Rule
    val rule = CoreTestRule()

    @get:Rule
    val backend = FakeBackend()

    @get:Rule
    val logs = LogRecorder()

    private lateinit var harness: MainCoreHarness

    @Before
    fun setUp() {
        harness = MainCoreHarness(backend, rule)
    }

    @After
    fun tearDown() {
        harness.close()
    }

    @Test
    fun whenNavigateToContacts_thenContactsShown() {
        harness.mainViewModel().navigateToContacts()

        assertThat(harness.navigator.calls.values).containsExactly(NavigationCall.ToContacts)
    }

    @Test
    fun givenNoUserRow_whenResolveStartDestination_thenNavigatesToLogin() {
        val viewModel = harness.mainViewModel()
        assertThat(viewModel.startResolved.value).isEqualTo(false)

        viewModel.resolveStartDestination()

        assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToLogin)
        assertThat(viewModel.startResolved.value).isEqualTo(true)
    }

    @Test
    fun givenLoggedInUser_whenResolveStartDestination_thenNavigatesToContacts() {
        harness.givenLoggedInUser()
        val viewModel = harness.mainViewModel()

        viewModel.resolveStartDestination()

        assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToContacts)
        assertThat(viewModel.startResolved.value).isEqualTo(true)
    }

    @Test
    fun givenUserLoggedIn_whenNavigateToProfile_thenProfileShown() {
        harness.givenLoggedInUser()

        harness.mainViewModel().navigateToProfile()

        assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToProfile)
    }

    @Test
    fun givenUserLoggedOut_whenNavigateToProfile_thenLoginShown() {
        harness.mainViewModel().navigateToProfile()

        assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToLogin)
    }

    @Test
    fun givenLoginStatusChangesLater_whenNavigateToProfile_thenOnlyCurrentStatusUsed() =
        runTest {
            val viewModel = harness.mainViewModel()
            // The DAO emits synchronously under the test dispatchers, so StateFlow conflates the initial Unknown.
            assertThat(viewModel.session.value).isEqualTo(SessionState.Unknown)
            viewModel.session.test {
                assertThat(awaitItem()).isEqualTo(SessionState.LoggedOut)

                viewModel.navigateToProfile()
                assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToLogin)
                harness.givenLoggedInUser()
                // The DAO has propagated the new status, so a stale navigation would have been triggered by now.
                assertThat(awaitItem()).isEqualTo(SessionState.LoggedIn)

                assertThat(harness.navigator.calls.values).containsExactly(NavigationCall.ToLogin)
            }
        }

    @Test
    fun givenDatabaseClosed_whenNavigateToProfile_thenLoginShownAndErrorLogged() {
        val viewModel = harness.mainViewModel()
        harness.driver.close()

        viewModel.navigateToProfile()

        assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToLogin)
        assertThat(logs.awaitError().message).isEqualTo("Error checking login status")
    }

    @Test
    fun givenLoginStatusChanges_whenObservingCurrentUser_thenAvatarUserFollowsSession() =
        runTest {
            val viewModel = harness.mainViewModel()
            viewModel.currentUser.test {
                assertThat(awaitItem()).isNull()

                harness.givenLoggedInUser()
                val user = awaitItem()
                assertThat(user?.username).isEqualTo("anna")
                assertThat(user?.firstName).isEqualTo("Anna")
                assertThat(user?.lastName).isEqualTo("Puig")

                harness.logoutUserRow()
                assertThat(awaitItem()).isNull()
                expectNoEvents()
            }
        }

    @Test
    fun givenDatabaseClosed_whenObservingCurrentUser_thenNoUserAndErrorLogged() =
        runTest {
            val viewModel = harness.mainViewModel()
            harness.driver.close()

            viewModel.currentUser.test {
                assertThat(awaitItem()).isNull()
                assertThat(logs.awaitError().message).isEqualTo("Error observing the current user")
                expectNoEvents()
            }
        }

    @Test
    fun givenLoginStatusChanges_whenObservingSession_thenEachStatusEmitted() =
        runTest {
            val viewModel = harness.mainViewModel()
            // The DAO emits synchronously under the test dispatchers, so StateFlow conflates the initial Unknown.
            assertThat(viewModel.session.value).isEqualTo(SessionState.Unknown)
            viewModel.session.test {
                assertThat(awaitItem()).isEqualTo(SessionState.LoggedOut)

                harness.givenLoggedInUser()
                assertThat(awaitItem()).isEqualTo(SessionState.LoggedIn)
                harness.logoutUserRow()
                assertThat(awaitItem()).isEqualTo(SessionState.LoggedOut)
                expectNoEvents()
            }
        }

    @Test
    fun givenSessionFlowFails_whenObserving_thenStateStaysUnknown() =
        runTest {
            val viewModel = harness.mainViewModel()
            harness.driver.close()

            viewModel.session.test {
                assertThat(awaitItem()).isEqualTo(SessionState.Unknown)
                assertThat(logs.awaitError().message).isEqualTo("Error observing login status")
                expectNoEvents()
            }
        }
}
