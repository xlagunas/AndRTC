package cat.xlagunas.viv.navigation

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import cat.xlagunas.viv.call.CallLauncher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class CommandNavigatorTest {
    private val calls = mutableListOf<List<Any?>>()
    private val navigator =
        CommandNavigator(
            CallLauncher { contactId, contactName, contactUsername, contactImageUrl ->
                calls.add(listOf(contactId, contactName, contactUsername, contactImageUrl))
            },
        )

    @Test
    fun givenNobodyCollecting_whenNavigating_thenCommandsArriveLaterInOrder() =
        runTest {
            navigator.navigateToLogin()
            navigator.navigateToRegistration()

            navigator.commands.test {
                assertThat(awaitItem()).isEqualTo(NavCommand.Root(Route.Login))
                assertThat(awaitItem()).isEqualTo(NavCommand.Push(Route.Registration))
                expectNoEvents()
            }
        }

    @Test
    fun givenEachDestination_whenNavigating_thenRootsAndPushesMatchAndroid() =
        runTest {
            navigator.commands.test {
                navigator.navigateToContacts()
                assertThat(awaitItem()).isEqualTo(NavCommand.Root(Route.Contacts))
                navigator.navigateToNotifications()
                assertThat(awaitItem()).isEqualTo(NavCommand.Root(Route.Notifications))
                navigator.navigateToLogin()
                assertThat(awaitItem()).isEqualTo(NavCommand.Root(Route.Login))
                navigator.navigateToProfile()
                assertThat(awaitItem()).isEqualTo(NavCommand.Push(Route.Profile))
                navigator.navigateToRegistration()
                assertThat(awaitItem()).isEqualTo(NavCommand.Push(Route.Registration))
            }
        }

    @Test
    fun givenSocialRegistration_whenNavigating_thenNothingIsSent() =
        runTest {
            navigator.commands.test {
                navigator.navigateToSocialRegistration()
                navigator.navigateToContacts()

                assertThat(awaitItem()).isEqualTo(NavCommand.Root(Route.Contacts))
            }
        }

    @Test
    fun givenContact_whenStartCall_thenLauncherGetsIt() {
        navigator.startCall(7, "Jordi", "jordi", null)

        assertThat(calls).containsExactly(listOf(7L, "Jordi", "jordi", null))
    }
}
