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
import androidx.compose.ui.test.assertIsEnabled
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
import cat.xlagunas.core.message.AppMessage
import cat.xlagunas.designsystem.components.VivMessages
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.error_authentication
import cat.xlagunas.resources.error_unknown
import cat.xlagunas.resources.logout_error
import cat.xlagunas.resources.registration_successful
import cat.xlagunas.resources.retry
import cat.xlagunas.resources.social_identity_in_use
import cat.xlagunas.resources.social_link_unavailable
import cat.xlagunas.resources.social_linked
import cat.xlagunas.resources.social_unavailable
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.FakeNotificationPermission
import cat.xlagunas.test.utils.NavigationCall
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.http.FakeResponse
import cat.xlagunas.test.utils.http.ResponseGate
import cat.xlagunas.test.utils.http.heldBy
import cat.xlagunas.test.utils.http.httpError
import cat.xlagunas.test.utils.http.ok
import cat.xlagunas.user.core.UserCoreHarness
import cat.xlagunas.user.login.LoginHost
import cat.xlagunas.user.notifications.NotificationsHost
import cat.xlagunas.user.profile.ProfileHost
import cat.xlagunas.user.register.RegisterHost
import cat.xlagunas.user.social.SocialCredential
import cat.xlagunas.user.social.SocialRegisterHost
import cat.xlagunas.user.social.SocialSignIn
import cat.xlagunas.user.social.SocialSignInException
import cat.xlagunas.user.social.SocialSignInFailure
import cat.xlagunas.user.social.SocialSuggestion
import kotlinx.coroutines.CompletableDeferred
import org.jetbrains.compose.resources.getString
import kotlin.test.Test

// Much less than what a message stays on screen (10 s).
private const val SOON_MILLIS = 1_000L

/** The connection between ViewModels and screens that every Compose root shares. */
@OptIn(ExperimentalTestApi::class)
class HostsIosTest {
    private val rule = CoreTestRule()
    private val backend = FakeBackend()
    private val permission = FakeNotificationPermission()
    private val google = FakeGoogle()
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
            val social = harness.socialLoginViewModel()
            val error = getString(Res.string.error_authentication)
            show { LoginHost(viewModel, social, it, signIn = null) }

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
    fun givenTwoFailedLogins_whenThirdStarts_thenNoOldErrorIsLeft() =
        hostTest {
            backend.respondTo("POST", "/auth", httpError(401))
            val viewModel = harness.loginViewModel()
            val social = harness.socialLoginViewModel()
            val error = getString(Res.string.error_authentication)
            show { LoginHost(viewModel, social, it, signIn = null) }
            onNodeWithTag("login_username").performTextInput("anna")
            onNodeWithTag("login_password").performTextInput("wrong")
            onNodeWithTag("login_button").performClick()
            awaitText(error)
            onNodeWithTag("login_button").performClick()
            waitUntil(timeoutMillis = 5_000) { backend.requests.size == 2 }
            awaitText(error)

            val answer = ResponseGate()
            backend.respondTo("POST", "/auth", httpError(401).heldBy(answer))
            onNodeWithTag("login_button").performClick()
            mainClock.advanceTimeBy(SOON_MILLIS)
            waitForIdle()

            assertThat(count(error)).isEqualTo(0)
            answer.release()
        }

    @Test
    fun givenNewMessage_whenShown_thenReplacesTheOneOnScreen() =
        hostTest {
            lateinit var messages: VivMessages
            show { messages = it }

            runOnUiThread { messages.show { "First" } }
            awaitText("First")
            runOnUiThread { messages.show { "Second" } }
            mainClock.advanceTimeBy(SOON_MILLIS)
            waitForIdle()

            assertThat(count("First")).isEqualTo(0)
            assertThat(count("Second")).isEqualTo(1)
        }

    @Test
    fun givenRegistered_whenScreenCloses_thenMessageIsStillShown() =
        hostTest {
            backend.respondTo("PUT", "/user/", ok())
            var open by mutableStateOf(true)
            val viewModel = harness.registerViewModel()
            val social = harness.socialLoginViewModel()
            show { if (open) RegisterHost(viewModel, social, it, signIn = null, onBack = {}) }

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
            show { ProfileHost(viewModel, it, permission, signIn = null, onBack = {}) }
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
                    ProfileHost(viewModel, it, permission, signIn = null, onBack = {})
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

    // iOS has no switch in its settings until the app has asked once.
    @Test
    fun givenPermissionNeverAsked_whenNotificationsRowTapped_thenAsksInsteadOfOpeningSettings() =
        hostTest {
            harness.givenLoggedInUser()
            harness.notificationAccess.enabled = false
            harness.notificationAccess.permissionNeeded = true
            permission.onRequest = {
                harness.notificationAccess.enabled = true
                harness.notificationAccess.permissionNeeded = false
            }
            val viewModel = harness.profileViewModel()
            show { ProfileHost(viewModel, it, permission, signIn = null, onBack = {}) }
            waitUntil { onAllNodesWithTag("profile_notifications_off").fetchSemanticsNodes().isNotEmpty() }

            onNodeWithTag("profile_notifications_off").performClick()
            waitForIdle()

            assertThat(permission.requests).isEqualTo(1)
            assertThat(permission.settingsOpened).isEqualTo(0)
            onNodeWithTag("profile_notifications_off").assertDoesNotExist()
        }

    @Test
    fun givenGoogle_whenLoginTapped_thenAskedOnceWithTheNonceAndLoggedIn() =
        hostTest {
            givenGoogleKnowsTheUser()
            showLogin(google)

            onNodeWithTag("login_google").performScrollTo().performClick()

            awaitNavigation()
            waitForIdle()
            assertThat(google.nonces).containsExactly("nonce-1")
            assertThat(bodyOf("/auth/social")).isEqualTo("""{"provider":"google","idToken":"id-token"}""")
            assertThat(harness.navigator.calls.values).containsExactly(NavigationCall.ToContacts)
        }

    // Google's page covers the app, which stops and starts its screen.
    @Test
    fun givenGooglePageOpen_whenTheAppStopsAndComesBack_thenAskedOnceAndLoggedIn() =
        hostTest {
            givenGoogleKnowsTheUser()
            val page = CompletableDeferred<Unit>()
            google.onAsked = { page.await() }
            val owner = TestLifecycleOwner()
            runOnUiThread { owner.registry.currentState = Lifecycle.State.RESUMED }
            val viewModel = harness.loginViewModel()
            val social = harness.socialLoginViewModel()
            show {
                CompositionLocalProvider(LocalLifecycleOwner provides owner) { LoginHost(viewModel, social, it, google) }
            }
            onNodeWithTag("login_google").performScrollTo().performClick()
            waitUntil { google.nonces.isNotEmpty() }

            runOnUiThread { owner.registry.currentState = Lifecycle.State.CREATED }
            waitForIdle()
            runOnUiThread { owner.registry.currentState = Lifecycle.State.RESUMED }
            waitForIdle()
            page.complete(Unit)

            awaitNavigation()
            assertThat(google.nonces).containsExactly("nonce-1")
            assertThat(harness.navigator.calls.values).containsExactly(NavigationCall.ToContacts)
        }

    @Test
    fun givenGoogleUnavailable_whenLoginTapped_thenMessageShownOnce() =
        hostTest {
            givenNonce()
            google.failure = SocialSignInFailure.Unavailable
            val error = getString(Res.string.social_unavailable)
            showLogin(google)

            onNodeWithTag("login_google").performScrollTo().performClick()

            awaitText(error)
            waitUntil(timeoutMillis = 20_000) { count(error) == 0 }
            waitForIdle()
            assertThat(count(error)).isEqualTo(0)
            onNodeWithTag("login_google").assertIsEnabled()
        }

    @Test
    fun givenGoogleFailedBefore_whenTappedAgain_thenNoOldErrorIsLeft() =
        hostTest {
            givenNonce()
            google.failure = SocialSignInFailure.Unavailable
            val error = getString(Res.string.social_unavailable)
            showLogin(google)
            onNodeWithTag("login_google").performScrollTo().performClick()
            awaitText(error)

            val answer = ResponseGate()
            backend.respondTo("POST", "/auth/social/nonce", ok("user/social_nonce.json").heldBy(answer))
            onNodeWithTag("login_google").performClick()
            mainClock.advanceTimeBy(SOON_MILLIS)
            waitForIdle()

            assertThat(count(error)).isEqualTo(0)
            answer.release()
        }

    @Test
    fun givenGoogleCancelled_whenLoginTapped_thenNoMessageAndEnabledAgain() =
        hostTest {
            givenNonce()
            google.failure = SocialSignInFailure.Cancelled
            showLogin(google)

            onNodeWithTag("login_google").performScrollTo().performClick()

            waitUntil { google.nonces.isNotEmpty() }
            waitForIdle()
            assertThat(count(getString(Res.string.social_unavailable))).isEqualTo(0)
            onNodeWithTag("login_google").assertIsEnabled()
        }

    @Test
    fun givenNoSignIn_whenLoginShown_thenNoGoogleButton() =
        hostTest {
            showLogin(null)

            onNodeWithTag("login_button").assertExists()
            onNodeWithTag("login_google").assertDoesNotExist()
        }

    @Test
    fun givenNoSignIn_whenRegisterShown_thenNoGoogleButton() =
        hostTest {
            showRegister(null)

            onNodeWithTag("register_button").assertExists()
            onNodeWithTag("register_google").assertDoesNotExist()
        }

    @Test
    fun givenNoSignIn_whenProfileShown_thenNoLinkButton() =
        hostTest {
            showProfile(null)

            onNodeWithTag("logout_button").assertExists()
            onNodeWithTag("profile_link_google").assertDoesNotExist()
        }

    @Test
    fun givenPendingLinking_whenLoginShown_thenLinkingAndNoGoogleButton() =
        hostTest {
            harness.pendingSocialLogin.startLinking("id-token")
            showLogin(google)

            onNodeWithTag("login_cancel_linking").assertExists()
            onNodeWithTag("login_google").assertDoesNotExist()
        }

    @Test
    fun givenExpiredTokenToLink_whenPasswordLogin_thenGoogleIsAskedAgain() =
        hostTest {
            givenGoogleKnowsTheUser()
            backend.respondTo("POST", "/auth", ok("user/auth_token.json"))
            backend.respondTo("POST", "/user/identities", expiredToken())
            google.onAsked = { backend.respondTo("POST", "/user/identities", FakeResponse(code = 204)) }
            harness.pendingSocialLogin.startLinking("old-token")
            showLogin(google)

            onNodeWithTag("login_username").performTextInput("anna")
            onNodeWithTag("login_password").performTextInput("secret")
            onNodeWithTag("login_button").performScrollTo().performClick()

            awaitNavigation()
            assertThat(google.nonces).containsExactly("nonce-1")
            assertThat(harness.appMessages.pending.value).isEqualTo(AppMessage.GoogleLinked)
        }

    @Test
    fun givenGoogle_whenRegisterTapped_thenLoggedIn() =
        hostTest {
            givenGoogleKnowsTheUser()
            showRegister(google)

            onNodeWithTag("register_google").performScrollTo().performClick()

            awaitNavigation()
            assertThat(google.nonces).containsExactly("nonce-1")
            assertThat(harness.navigator.calls.values).containsExactly(NavigationCall.ToContacts)
        }

    @Test
    fun givenGoogle_whenLinkTapped_thenLinkedMessage() =
        hostTest {
            givenNonce()
            backend.respondTo("GET", "/user/", ok("user/user_anna.json"))
            backend.respondTo("POST", "/user/identities", FakeResponse(code = 204))
            showProfile(google)

            onNodeWithTag("profile_link_google").performScrollTo().performClick()

            awaitText(getString(Res.string.social_linked))
            assertThat(bodyOf("/user/identities")).isEqualTo("""{"provider":"google","idToken":"id-token"}""")
        }

    @Test
    fun givenLinkFailedBefore_whenTappedAgain_thenNoOldErrorIsLeft() =
        hostTest {
            givenNonce()
            google.failure = SocialSignInFailure.Unavailable
            val error = getString(Res.string.social_link_unavailable)
            showProfile(google)
            onNodeWithTag("profile_link_google").performScrollTo().performClick()
            awaitText(error)

            google.failure = SocialSignInFailure.Cancelled
            onNodeWithTag("profile_link_google").performClick()
            waitUntil { google.nonces.size == 2 }
            mainClock.advanceTimeBy(SOON_MILLIS)
            waitForIdle()

            assertThat(count(error)).isEqualTo(0)
        }

    @Test
    fun givenIdentityInUse_whenLinkTapped_thenItsMessage() =
        hostTest {
            givenNonce()
            backend.respondTo("POST", "/user/identities", json(409, """{"code":"IDENTITY_IN_USE"}"""))
            showProfile(google)

            onNodeWithTag("profile_link_google").performScrollTo().performClick()

            awaitText(getString(Res.string.social_identity_in_use))
        }

    @Test
    fun givenNothingPending_whenSocialRegisterShown_thenBackToLogin() =
        hostTest {
            showSocialRegister()

            awaitNavigation()
            assertThat(harness.navigator.calls.values).containsExactly(NavigationCall.ToLogin)
        }

    @Test
    fun givenServerError_whenCreateTapped_thenMessageShownOnce() =
        hostTest {
            givenRegistrationPending()
            backend.respondTo("POST", "/auth/social/register", httpError(500))
            val error = getString(Res.string.error_unknown)
            showSocialRegister()

            onNodeWithTag("social_create").performScrollTo().performClick()

            awaitText(error)
            waitUntil(timeoutMillis = 20_000) { count(error) == 0 }
            waitForIdle()
            assertThat(count(error)).isEqualTo(0)
            assertThat(harness.navigator.calls.values).isEqualTo(emptyList())
        }

    @Test
    fun givenExpiredToken_whenCreateTapped_thenGoogleIsAskedAgainAndRegistered() =
        hostTest {
            givenGoogleKnowsTheUser()
            givenRegistrationPending()
            backend.respondTo("POST", "/auth/social/register", expiredToken())
            showSocialRegister()

            onNodeWithTag("social_create").performScrollTo().performClick()

            awaitNavigation()
            assertThat(google.nonces).containsExactly("nonce-1")
            assertThat(harness.navigator.calls.values).containsExactly(NavigationCall.ToContacts)
        }

    private fun ComposeUiTest.showSocialRegister() {
        val viewModel = harness.socialRegisterViewModel()
        show { SocialRegisterHost(viewModel, it, google, onBack = {}) }
    }

    private fun givenRegistrationPending() =
        harness.pendingSocialLogin.startRegistration(
            "old-token",
            SocialSuggestion("anna", "Anna", "Puig", "anna@example.com", null),
        )

    private fun ComposeUiTest.showLogin(signIn: SocialSignIn?) {
        val viewModel = harness.loginViewModel()
        val social = harness.socialLoginViewModel()
        show { LoginHost(viewModel, social, it, signIn) }
    }

    private fun ComposeUiTest.showRegister(signIn: SocialSignIn?) {
        val viewModel = harness.registerViewModel()
        val social = harness.socialLoginViewModel()
        show { RegisterHost(viewModel, social, it, signIn, onBack = {}) }
    }

    private fun ComposeUiTest.showProfile(signIn: SocialSignIn?) {
        harness.givenLoggedInUser()
        val viewModel = harness.profileViewModel()
        show { ProfileHost(viewModel, it, permission, signIn, onBack = {}) }
        waitUntil { onAllNodesWithTag("profile_name").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun ComposeUiTest.awaitNavigation() =
        waitUntil(timeoutMillis = 5_000) {
            harness.navigator.calls.values
                .isNotEmpty()
        }

    private fun givenNonce() = backend.respondTo("POST", "/auth/social/nonce", ok("user/social_nonce.json"))

    private fun givenGoogleKnowsTheUser() {
        givenNonce()
        backend.respondTo("POST", "/auth/social", ok("user/social_authenticated.json"))
        backend.respondTo("GET", "/user/", ok("user/user_anna.json"))
        backend.respondTo("PUT", "/token/", ok())
    }

    private fun json(
        code: Int,
        body: String,
    ) = FakeResponse(code = code, body = body, json = true)

    private fun expiredToken() = json(401, """{"code":"INVALID_TOKEN"}""")

    private fun bodyOf(path: String) = backend.requests.single { it.path == path }.body

    private class FakeGoogle : SocialSignIn {
        val nonces = mutableListOf<String>()
        var failure: SocialSignInFailure? = null
        var onAsked: suspend () -> Unit = {}

        override suspend fun signIn(nonce: String): SocialCredential {
            nonces += nonce
            onAsked()
            failure?.let { throw SocialSignInException(it) }
            return SocialCredential("id-token")
        }
    }

    private class TestLifecycleOwner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this)
        override val lifecycle: Lifecycle get() = registry
    }
}
