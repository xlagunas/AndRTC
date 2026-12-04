package cat.xlagunas.viv.home

import android.app.Application
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.LogRecorder
import cat.xlagunas.test.utils.NavigationCall
import cat.xlagunas.test.utils.http.FakeBackend
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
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
    fun givenLoginStatusChangesLater_whenNavigateToProfile_thenOnlyCurrentStatusUsed() {
        val viewModel = harness.mainViewModel()
        val loggedIn = harness.record(viewModel.isUserLoggedIn)
        loggedIn.awaitValue { !it }

        viewModel.navigateToProfile()
        assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToLogin)
        harness.givenLoggedInUser()
        // Room has propagated the new status, so a stale navigation would have been triggered by now.
        loggedIn.awaitValue { it }

        assertThat(harness.navigator.calls.values).containsExactly(NavigationCall.ToLogin)
    }

    @Test
    fun givenDatabaseClosed_whenNavigateToProfile_thenLoginShownAndErrorLogged() {
        val viewModel = harness.mainViewModel()
        harness.database.close()

        viewModel.navigateToProfile()

        assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToLogin)
        assertThat(logs.awaitError().message).isEqualTo("Error checking login status")
    }

    @Test
    fun givenLoginStatusChanges_whenObservingIsUserLoggedIn_thenEachStatusEmitted() {
        val loggedIn = harness.record(harness.mainViewModel().isUserLoggedIn)
        loggedIn.awaitValue { !it }

        harness.givenLoggedInUser()
        loggedIn.awaitValue { it }
        harness.logoutUserRow()

        assertThat(loggedIn.awaitCount(3)).containsExactly(false, true, false)
    }
}
