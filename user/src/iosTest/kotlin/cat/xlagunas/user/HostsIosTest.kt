package cat.xlagunas.user

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import cat.xlagunas.designsystem.components.VivMessages
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.error_authentication
import cat.xlagunas.resources.logout_error
import cat.xlagunas.resources.registration_successful
import cat.xlagunas.resources.retry
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.FakeNotificationPermission
import cat.xlagunas.test.utils.NavigationCall
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.http.httpError
import cat.xlagunas.test.utils.http.ok
import cat.xlagunas.user.core.UserCoreHarness
import cat.xlagunas.user.login.LoginHost
import cat.xlagunas.user.notifications.NotificationsHost
import cat.xlagunas.user.profile.ProfileHost
import cat.xlagunas.user.register.RegisterHost
import kotlinx.coroutines.CompletableDeferred
import org.jetbrains.compose.resources.getString
import kotlin.test.Test

/** The connection between ViewModels and screens that every Compose root shares. */
@OptIn(ExperimentalTestApi::class)
class HostsIosTest {
    private val rule = CoreTestRule()
    private val backend = FakeBackend()
    private val permission = FakeNotificationPermission()
    private lateinit var harness: UserCoreHarness

    private fun hostTest(test: suspend ComposeUiTest.() -> Unit) =
        rule.wrap {
            backend.wrap {
                harness = UserCoreHarness(backend, rule)
                try {
                    runComposeUiTest { test() }
                } finally {
                    harness.close()
                }
            }
        }

    private fun ComposeUiTest.show(host: @Composable (VivMessages) -> Unit) =
        setContent {
            VivTheme {
                val scope = rememberCoroutineScope()
                val messages = remember { VivMessages(SnackbarHostState(), scope) }
                Box {
                    host(messages)
                    SnackbarHost(messages.hostState)
                }
            }
        }

    private fun ComposeUiTest.awaitText(text: String) = waitUntil(timeoutMillis = 5_000) { count(text) == 1 }

    private fun ComposeUiTest.count(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().size

    @Test
    fun givenWrongPassword_whenLoginFails_thenMessageShownOnce() =
        hostTest {
            backend.respondTo("POST", "/auth", httpError(401))
            val viewModel = harness.loginViewModel()
            val error = getString(Res.string.error_authentication)
            show { LoginHost(viewModel, it) }

            onNodeWithTag("login_username").performTextInput("anna")
            onNodeWithTag("login_password").performTextInput("wrong")
            onNodeWithTag("login_button").performClick()

            awaitText(error)
            // Handled at once, so nothing shows it again when it goes away.
            waitUntil(timeoutMillis = 20_000) { count(error) == 0 }
            waitForIdle()
            assertThat(count(error)).isEqualTo(0)
        }

    @Test
    fun givenRegistered_whenScreenCloses_thenMessageIsStillShown() =
        hostTest {
            backend.respondTo("PUT", "/user/", ok())
            var open by mutableStateOf(true)
            val viewModel = harness.registerViewModel()
            show { if (open) RegisterHost(viewModel, it, onBack = {}) }

            listOf(
                "register_username" to "acme",
                "register_first_name" to "Acme",
                "register_last_name" to "Tester",
                "register_email" to "acme@example.com",
                "register_password" to "secret",
            ).forEach { (tag, text) -> onNodeWithTag(tag).performScrollTo().performTextInput(text) }
            onNodeWithTag("register_button").performScrollTo().performClick()
            waitUntil(timeoutMillis = 5_000) { harness.navigator.calls.values.isNotEmpty() }
            waitForIdle()
            open = false
            waitForIdle()

            awaitText(getString(Res.string.registration_successful, "acme"))
        }

    @Test
    fun givenLogoutFails_whenRetryTapped_thenLogsOutAgain() =
        hostTest {
            harness.givenLoggedInUser()
            harness.pushTokenProvider.failure = IllegalStateException("offline")
            val viewModel = harness.profileViewModel()
            show { ProfileHost(viewModel, it, permission, onBack = {}) }
            waitUntil { onAllNodesWithTag("profile_name").fetchSemanticsNodes().isNotEmpty() }

            onNodeWithTag("logout_button").performClick()
            awaitText(getString(Res.string.logout_error))
            harness.pushTokenProvider.failure = null
            onNodeWithText(getString(Res.string.retry)).performClick()

            waitUntil { harness.navigator.calls.values.isNotEmpty() }
            assertThat(harness.navigator.calls.values).containsExactly(NavigationCall.ToLogin)
        }

    @Test
    fun givenAllowTappedTwice_whenRequestRuns_thenAskedOnce() =
        hostTest {
            val answer = CompletableDeferred<Unit>()
            permission.onRequest = { answer.await() }
            val viewModel = harness.notificationsViewModel()
            show { NotificationsHost(viewModel, permission) }

            onNodeWithTag("notifications_allow_button").performClick()
            onNodeWithTag("notifications_allow_button").performClick()
            waitForIdle()
            assertThat(permission.requests).isEqualTo(1)
            assertThat(harness.navigator.calls.values).isEqualTo(emptyList())

            answer.complete(Unit)
            waitForIdle()
            assertThat(harness.navigator.calls.values).containsExactly(NavigationCall.ToContacts)
        }

    @Test
    fun givenNotificationsTurnedOff_whenAppComesBack_thenYouSaysSo() =
        hostTest {
            harness.givenLoggedInUser()
            // iOS answers asynchronously: the access only changes once the refresh has run.
            var systemEnabled = true
            permission.onRefresh = { harness.notificationAccess.enabled = systemEnabled }
            val owner = TestLifecycleOwner()
            runOnUiThread { owner.registry.currentState = Lifecycle.State.RESUMED }
            val viewModel = harness.profileViewModel()
            show {
                CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                    ProfileHost(viewModel, it, permission, onBack = {})
                }
            }
            waitUntil { onAllNodesWithTag("profile_name").fetchSemanticsNodes().isNotEmpty() }
            onNodeWithTag("profile_notifications_off").assertDoesNotExist()

            systemEnabled = false
            runOnUiThread { owner.registry.currentState = Lifecycle.State.STARTED }
            waitForIdle()
            runOnUiThread { owner.registry.currentState = Lifecycle.State.RESUMED }
            waitForIdle()

            onNodeWithTag("profile_notifications_off").assertIsDisplayed()
            onNodeWithTag("profile_notifications_off").performClick()
            assertThat(permission.settingsOpened).isEqualTo(1)
        }

    private class TestLifecycleOwner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this)
        override val lifecycle: Lifecycle get() = registry
    }
}
