package cat.xlagunas.viv.ui

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.contacts_calls_unavailable
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.http.ok
import kotlinx.coroutines.CompletableDeferred
import org.jetbrains.compose.resources.getString
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class VivAppIosTest {
    private val rule = CoreTestRule()
    private val backend = FakeBackend()
    private lateinit var harness: VivAppHarness

    private fun appTest(test: suspend ComposeUiTest.() -> Unit) =
        rule.wrap {
            backend.wrap {
                harness = VivAppHarness(backend, rule)
                backend.respondTo("GET", "/contact/list", ok("contact/contact_list.json"))
                try {
                    runComposeUiTest { test() }
                } finally {
                    harness.close()
                }
            }
        }

    private fun ComposeUiTest.open() = setContent { VivApp(harness.navigator, harness.viewModelFactory, harness.permission) }

    private fun ComposeUiTest.has(tag: String) = onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.awaitTag(tag: String) = waitUntil(timeoutMillis = 5_000) { has(tag) }

    @Test
    fun givenLoggedOut_whenOpened_thenLogin() =
        appTest {
            open()

            awaitTag("login_username")
            onNodeWithTag("login_google").assertDoesNotExist()
        }

    @Test
    fun givenLoggedIn_whenOpened_thenContacts() =
        appTest {
            harness.givenLoggedInUser()

            open()

            awaitTag("search")
        }

    @Test
    fun givenLoggedInAndPermissionNeeded_whenNotNow_thenContacts() =
        appTest {
            harness.givenLoggedInUser()
            harness.notificationAccess.permissionNeeded = true
            open()
            awaitTag("notifications_screen")

            onNodeWithTag("notifications_not_now_button").performClick()

            awaitTag("search")
        }

    @Test
    fun givenProfile_whenLogout_thenLoginWithNothingBehind() =
        appTest {
            harness.givenLoggedInUser()
            open()
            awaitTag("action_profile")
            onNodeWithTag("action_profile").performClick()
            awaitTag("logout_button")

            onNodeWithTag("logout_button").performClick()

            awaitTag("login_username")
            waitUntil(timeoutMillis = 5_000) { !has("logout_button") && !has("search") }
        }

    @Test
    fun givenPermissionUnknown_whenOpened_thenRefreshedBeforeTheFirstScreen() =
        appTest {
            harness.givenLoggedInUser()
            val answer = CompletableDeferred<Unit>()
            harness.permission.onRefresh = {
                answer.await()
                harness.notificationAccess.permissionNeeded = true
            }
            open()
            waitForIdle()
            onNodeWithTag("search").assertDoesNotExist()
            onNodeWithTag("notifications_screen").assertDoesNotExist()

            answer.complete(Unit)

            awaitTag("notifications_screen")
        }

    @Test
    fun givenContact_whenCalled_thenSaysThatCallsAreUnavailable() =
        appTest {
            harness.givenLoggedInUser()
            open()
            awaitTag("call_friend_button")

            onNodeWithTag("call_friend_button").performClick()

            val text = getString(Res.string.contacts_calls_unavailable)
            waitForIdle()
            onNodeWithText(text).assertIsDisplayed()
        }
}
