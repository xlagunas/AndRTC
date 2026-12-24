package cat.xlagunas.viv.navigation

import androidx.compose.material3.Text
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import assertk.assertThat
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class NavigationIosTest {
    private lateinit var controller: NavController

    private fun navigationTest(test: ComposeUiTest.() -> Unit) =
        runComposeUiTest {
            setContent {
                val navController = rememberNavController()
                controller = navController
                NavHost(navController, startDestination = Route.Start) {
                    composable<Route.Start> { Text("start") }
                    composable<Route.Login> { Text("login") }
                    composable<Route.Contacts> { Text("contacts") }
                    composable<Route.Profile> { Text("profile") }
                }
            }
            navigate(NavCommand.Root(Route.Contacts))
            test()
        }

    private fun ComposeUiTest.navigate(command: NavCommand) {
        runOnUiThread { controller.execute(command) }
        waitForIdle()
    }

    private fun isOnContacts() = controller.currentDestination?.hasRoute(Route.Contacts::class) == true

    @Test
    fun givenProfileOpen_whenRootLogin_thenNothingIsBehindIt() =
        navigationTest {
            navigate(NavCommand.Push(Route.Profile))

            navigate(NavCommand.Root(Route.Login))

            assertThat(controller.currentDestination?.hasRoute(Route.Login::class) == true).isTrue()
            assertThat(controller.previousBackStackEntry).isNull()
        }

    @Test
    fun givenProfileOpen_whenGoBackTwiceAtOnce_thenContactsStays() =
        navigationTest {
            navigate(NavCommand.Push(Route.Profile))

            runOnUiThread {
                controller.goBack()
                controller.goBack()
            }
            waitForIdle()

            assertThat(isOnContacts()).isTrue()
        }

    @Test
    fun givenContacts_whenProfilePushedTwice_thenOneBackReturnsToContacts() =
        navigationTest {
            navigate(NavCommand.Push(Route.Profile))
            navigate(NavCommand.Push(Route.Profile))

            runOnUiThread { controller.goBack() }
            waitForIdle()

            assertThat(isOnContacts()).isTrue()
        }
}
