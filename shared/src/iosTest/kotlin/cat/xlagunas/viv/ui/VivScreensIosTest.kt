package cat.xlagunas.viv.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.NavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotEqualTo
import assertk.assertions.isTrue
import cat.xlagunas.contact.ui.ContactViewModel
import cat.xlagunas.contact.ui.add.AddContactViewModel
import cat.xlagunas.designsystem.components.VivMessages
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.contacts_calls_unavailable
import cat.xlagunas.resources.registration_successful
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.http.ok
import cat.xlagunas.user.login.LoginViewModel
import cat.xlagunas.user.profile.ProfileViewModel
import cat.xlagunas.viv.navigation.NativeNavigation
import cat.xlagunas.viv.navigation.NativeScreen
import cat.xlagunas.viv.navigation.Route
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSDate
import platform.Foundation.NSRunLoop
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.Foundation.runUntilDate
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import kotlin.test.Test

/**
 * The whole app on the real UIKit stack. Only the drawing is different: a test process has no Metal, so the
 * test draws every screen that UIKit has not closed yet, each over the one behind it.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalForeignApi::class)
class VivScreensIosTest {
    private val rule = CoreTestRule()
    private val backend = FakeBackend()
    private lateinit var harness: VivScreensHarness
    private lateinit var screens: ComposeScreens
    private lateinit var navigation: NativeNavigation

    private val voiceOver = mutableStateOf(false)
    private val backInput = BackInput()

    /** What Compose has on a phone: a source of back events that is off while nobody handles them. */
    private class BackInput : NavigationEventInput() {
        var isOn = false
            private set

        override fun onHasEnabledHandlersChanged(hasEnabledHandlers: Boolean) {
            isOn = hasEnabledHandlers
        }

        fun back() = dispatchOnBackCompleted()
    }

    private val contents = mutableMapOf<UIViewController, @Composable () -> Unit>()
    private val open = mutableStateOf(emptyList<NativeScreen>())

    private fun appTest(test: suspend ComposeUiTest.() -> Unit) =
        rule.wrap {
            backend.wrap {
                harness = VivScreensHarness(backend, rule)
                backend.respondTo("GET", "/contact/list", ok("contact/contact_list.json"))
                screens =
                    ComposeScreens(
                        viewModelFactory = harness.viewModelFactory,
                        messages = VivMessages(SnackbarHostState(), rule.testScope),
                        permission = harness.permission,
                        voiceOver = voiceOver,
                        onBack = { route -> rule.testScope.launch { navigation.goBack(from = route) } },
                        host = { content -> UIViewController().also { contents[it] = content } },
                    )
                navigation = NativeNavigation(createScreen = { screens.create(it).tracked() }, screens::onSettled, animated = false)
                val window = UIWindow(CGRectMake(0.0, 0.0, 390.0, 844.0))
                window.rootViewController = navigation.controller
                window.setHidden(false)
                try {
                    runComposeUiTest { test() }
                } finally {
                    window.setHidden(true)
                    window.rootViewController = null
                    harness.close()
                }
            }
        }

    /** The same screen, drawn by the test until it is closed. */
    private fun NativeScreen.tracked(): NativeScreen {
        lateinit var screen: NativeScreen
        screen =
            NativeScreen(route, controller) {
                onClosed()
                open.value -= screen
            }
        open.value += screen
        return screen
    }

    private fun ComposeUiTest.open() =
        setContent {
            val events = remember { NavigationEventDispatcher().apply { addInput(backInput) } }
            val owner =
                remember {
                    object : NavigationEventDispatcherOwner {
                        override val navigationEventDispatcher = events
                    }
                }
            CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides owner) {
                open.value.forEach { screen -> key(screen) { contents.getValue(screen.controller)() } }
            }
            LaunchedEffect(Unit) {
                harness.navigator.commands.collect { command ->
                    // On a phone the old screen has the frames of the transition to react to what happened. Here
                    // there are no animations: one frame draws the change, and by the next its effects have run.
                    repeat(2) { withFrameNanos { } }
                    navigation.execute(command)
                }
            }
        }

    private fun ComposeUiTest.has(tag: String) = onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    /** Lets both Compose and UIKit work. */
    private fun ComposeUiTest.await(condition: ComposeUiTest.() -> Boolean) =
        waitUntil(timeoutMillis = 5_000) {
            condition().also { NSRunLoop.currentRunLoop.runUntilDate(NSDate.dateWithTimeIntervalSinceNow(0.01)) }
        }

    private fun ComposeUiTest.awaitTag(tag: String) = await { has(tag) }

    private fun ComposeUiTest.awaitRoutes(vararg routes: Route) = await { open.value.map { it.route } == routes.toList() }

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
    fun givenContacts_whenProfileOpensAndCloses_thenOnlyItsViewModelIsCleared() =
        appTest {
            harness.givenLoggedInUser()
            open()
            awaitTag("action_profile")
            awaitRoutes(Route.Contacts)
            assertThat(harness.aliveViewModels).containsExactlyInAnyOrder(ContactViewModel::class, AddContactViewModel::class)

            onNodeWithTag("action_profile").performClick()
            awaitTag("logout_button")
            assertThat(harness.aliveViewModels)
                .containsExactlyInAnyOrder(ContactViewModel::class, AddContactViewModel::class, ProfileViewModel::class)

            onNodeWithTag("profile_back").performClick()
            await { !has("logout_button") }
            assertThat(harness.aliveViewModels).containsExactlyInAnyOrder(ContactViewModel::class, AddContactViewModel::class)
        }

    @Test
    fun givenClosedScreen_whenComposeDrawsItOnceMore_thenItsViewModelStaysCleared() =
        appTest {
            lateinit var content: @Composable () -> Unit
            val login =
                ComposeScreens(
                    viewModelFactory = harness.viewModelFactory,
                    messages = VivMessages(SnackbarHostState(), rule.testScope),
                    permission = harness.permission,
                    voiceOver = voiceOver,
                    onBack = {},
                    host = { UIViewController().apply { content = it } },
                ).create(Route.Login)
            val times = mutableStateOf(1)
            setContent { key(times.value) { content() } }
            awaitTag("login_username")
            assertThat(harness.aliveViewModels).containsExactly(LoginViewModel::class)

            login.onClosed()
            times.value++
            waitForIdle()

            assertThat(harness.aliveViewModels).isEmpty()
        }

    @Test
    fun givenProfileAndVoiceOver_whenItsBackGesture_thenContacts() =
        appTest {
            harness.givenLoggedInUser()
            voiceOver.value = true
            open()
            awaitTag("action_profile")
            onNodeWithTag("action_profile").performClick()
            awaitTag("logout_button")

            runOnIdle { backInput.back() }

            awaitRoutes(Route.Contacts)
            onNodeWithTag("search").assertExists()
        }

    /** With a handler, Compose would turn on a back swipe of its own, which fights with the one of UIKit. */
    @Test
    fun givenNoVoiceOver_whenProfileOpens_thenComposeHandlesNoBack() =
        appTest {
            harness.givenLoggedInUser()
            open()
            awaitTag("action_profile")
            onNodeWithTag("action_profile").performClick()
            awaitTag("logout_button")
            assertThat(backInput.isOn).isFalse()

            voiceOver.value = true
            waitForIdle()
            assertThat(backInput.isOn).isTrue()

            voiceOver.value = false
            waitForIdle()
            assertThat(backInput.isOn).isFalse()
        }

    /** Compose only works out the accessibility positions again when something changes in its semantics. */
    @Test
    fun givenScreen_whenUIKitHasMovedIt_thenItsSemanticsChange() =
        appTest {
            open()
            awaitTag("login_username")
            waitForIdle()

            fun semantics() = onRoot().fetchSemanticsNode().children.map { it.config }
            val before = semantics()
            assertThat(semantics()).isEqualTo(before)

            screens.onSettled()
            waitForIdle()

            assertThat(semantics()).isNotEqualTo(before)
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
            await { !has("logout_button") && !has("search") }
            assertThat(harness.aliveViewModels).containsExactlyInAnyOrder(LoginViewModel::class)
        }

    @Test
    fun givenRegistered_whenLoginOpens_thenTheMessageIsStillVisible() =
        appTest {
            backend.respondTo("PUT", "/user/", ok())
            open()
            awaitTag("login_create_account")
            onNodeWithTag("login_create_account").performClick()
            awaitTag("register_username")
            listOf(
                "register_username" to "acme",
                "register_first_name" to "Acme",
                "register_last_name" to "Tester",
                "register_email" to "acme@example.com",
                "register_password" to "secret",
            ).forEach { (field, text) -> onNodeWithTag(field).performScrollTo().performTextInput(text) }

            onNodeWithTag("register_button").performScrollTo().performClick()

            await { has("login_username") && !has("register_username") }
            onNodeWithText(getString(Res.string.registration_successful, "acme")).assertIsDisplayed()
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
