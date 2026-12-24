package cat.xlagunas.user.core

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.NavigationCall
import cat.xlagunas.test.utils.http.FakeBackend
import kotlin.test.Test

class NotificationsCoreTest {
    private val rule = CoreTestRule()
    private val backend = FakeBackend()

    private lateinit var harness: UserCoreHarness

    private fun coreTest(test: () -> Unit) =
        rule.wrap {
            backend.wrap {
                harness = UserCoreHarness(backend, rule)
                harness.notificationAccess.permissionNeeded = true
                try {
                    test()
                } finally {
                    harness.close()
                }
            }
        }

    @Test
    fun givenPageShown_whenAnswered_thenContacts() =
        coreTest {
            harness.notificationsViewModel().onAnswered()

            assertThat(harness.navigator.calls.values).containsExactly(NavigationCall.ToContacts)
        }

    @Test
    fun givenPageShown_whenAnsweredTwice_thenContactsOnce() =
        coreTest {
            val viewModel = harness.notificationsViewModel()

            viewModel.onAnswered()
            viewModel.onAnswered()

            assertThat(harness.navigator.calls.values).containsExactly(NavigationCall.ToContacts)
        }

    @Test
    fun givenRequestInFlight_whenAllowTappedAgain_thenNoSecondRequest() =
        coreTest {
            val viewModel = harness.notificationsViewModel()

            assertThat(viewModel.startRequest()).isTrue()
            assertThat(viewModel.startRequest()).isFalse()
        }

    @Test
    fun givenRequestInFlight_whenNotNowTapped_thenWaitsForTheRequest() =
        coreTest {
            val viewModel = harness.notificationsViewModel()
            viewModel.startRequest()

            viewModel.onAnswered()
            assertThat(harness.navigator.calls.values).isEmpty()

            viewModel.onRequestFinished()
            viewModel.onAnswered()
            assertThat(harness.navigator.calls.values).containsExactly(NavigationCall.ToContacts)
        }

    @Test
    fun givenRequestFinishedButPageStillShown_whenAllowTapped_thenRequestsAgain() =
        coreTest {
            val viewModel = harness.notificationsViewModel()
            viewModel.startRequest()
            viewModel.onRequestFinished()

            assertThat(viewModel.startRequest()).isTrue()
        }
}
