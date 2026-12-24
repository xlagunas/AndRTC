package cat.xlagunas.user.core

import assertk.assertThat
import assertk.assertions.containsExactly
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
}
