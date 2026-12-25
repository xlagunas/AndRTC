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
import kotlin.test.Test

class MainCoreTest {
    private val rule = CoreTestRule()
    private val backend = FakeBackend()
    private val logs = LogRecorder()

    private lateinit var harness: MainCoreHarness

    private fun coreTest(test: () -> Unit) =
        rule.wrap {
            backend.wrap {
                logs.wrap {
                    harness = MainCoreHarness(backend, rule)
                    try {
                        test()
                    } finally {
                        harness.close()
                    }
                }
            }
        }

    @Test
    fun whenNavigateToContacts_thenContactsShown() =
        coreTest {
            harness.mainViewModel().navigateToContacts()

            assertThat(harness.navigator.calls.values).containsExactly(NavigationCall.ToContacts)
        }

    @Test
    fun givenNoUserRow_whenResolveStartDestination_thenNavigatesToLogin() =
        coreTest {
            val viewModel = harness.mainViewModel()
            assertThat(viewModel.startResolved.value).isEqualTo(false)

            viewModel.resolveStartDestination()

            assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToLogin)
            assertThat(viewModel.startResolved.value).isEqualTo(true)
        }

    @Test
    fun givenLoggedInUser_whenResolveStartDestination_thenNavigatesToContacts() =
        coreTest {
            harness.givenLoggedInUser()
            val viewModel = harness.mainViewModel()

            viewModel.resolveStartDestination()

            assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToContacts)
            assertThat(viewModel.startResolved.value).isEqualTo(true)
        }

    @Test
    fun givenLoggedInUserAndPermissionNeeded_whenResolveStartDestination_thenNavigatesToNotifications() =
        coreTest {
            harness.givenLoggedInUser()
            harness.notificationAccess.permissionNeeded = true
            val viewModel = harness.mainViewModel()

            viewModel.resolveStartDestination()

            assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToNotifications)
            assertThat(viewModel.startResolved.value).isEqualTo(true)
        }

    @Test
    fun givenLoginStatusChanges_whenObservingSession_thenEachStatusEmitted() =
        coreTest {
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
        }

    @Test
    fun givenSessionFlowFails_whenObserving_thenStateStaysUnknown() =
        coreTest {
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
}
