package cat.xlagunas.viv.home

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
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
    fun givenLoggedInUserAndPermissionNeeded_whenResolveStartDestination_thenNavigatesToNotifications() {
        harness.givenLoggedInUser()
        harness.notificationAccess.permissionNeeded = true
        val viewModel = harness.mainViewModel()

        viewModel.resolveStartDestination()

        assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToNotifications)
        assertThat(viewModel.startResolved.value).isEqualTo(true)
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
