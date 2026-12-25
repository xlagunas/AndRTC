package cat.xlagunas.viv.navigation

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.runBlocking
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSDate
import platform.Foundation.NSRunLoop
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.Foundation.runUntilDate
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * The real UIKit stack, with empty screens. It needs a window, or UIKit never says that a screen is shown,
 * and no animations: the ones of UIKit kill the test process. See [NativeNavigationTransitionTest] for them.
 */
@OptIn(ExperimentalForeignApi::class)
class NativeNavigationTest {
    private val created = mutableListOf<NativeScreen>()
    private val closed = mutableListOf<Route>()
    private var settled = 0

    private val navigation =
        NativeNavigation(
            createScreen = { route -> NativeScreen(route, UIViewController(), onClosed = { closed += route }).also { created += it } },
            onSettled = { settled++ },
            animated = false,
        )
    private val window = UIWindow(CGRectMake(0.0, 0.0, 390.0, 844.0))

    private val stack: List<Route>
        get() = navigation.controller.viewControllers.map { shown -> created.single { it.controller == shown }.route }

    @BeforeTest
    fun showWindow() {
        window.rootViewController = navigation.controller
        window.setHidden(false)
        settle()
    }

    @AfterTest
    fun hideWindow() {
        window.setHidden(true)
        window.rootViewController = null
    }

    /** Runs the main loop until UIKit says that the change is on screen. */
    private fun settle(change: () -> Unit = {}) {
        val before = settled
        change()
        val start = TimeSource.Monotonic.markNow()
        while (settled == before && start.elapsedNow() < 5.seconds) {
            NSRunLoop.currentRunLoop.runUntilDate(NSDate.dateWithTimeIntervalSinceNow(0.01))
        }
        assertThat(settled).isGreaterThan(before)
    }

    private fun execute(command: NavCommand) = runBlocking { navigation.execute(command) }

    private fun goBack(from: Route) = runBlocking { navigation.goBack(from) }

    private fun givenProfileOverContacts() {
        settle { execute(NavCommand.Root(Route.Contacts)) }
        settle { execute(NavCommand.Push(Route.Profile)) }
    }

    /** From the edge, and from anywhere since iOS 26. */
    private fun backSwipesBegin(): List<Boolean> =
        with(navigation.controller) { listOf(interactivePopGestureRecognizer, interactiveContentPopGestureRecognizer) }.map {
            val recognizer = checkNotNull(it)
            checkNotNull(recognizer.delegate).gestureRecognizerShouldBegin(recognizer)
        }

    @Test
    fun givenNew_whenShown_thenStart() {
        assertThat(stack).containsExactly(Route.Start)
    }

    @Test
    fun givenProfileOpen_whenRootLogin_thenNothingIsBehindIt() {
        givenProfileOverContacts()

        settle { execute(NavCommand.Root(Route.Login)) }

        assertThat(stack).containsExactly(Route.Login)
        assertThat(closed).containsExactlyInAnyOrder(Route.Start, Route.Contacts, Route.Profile)
    }

    @Test
    fun givenContacts_whenRootContacts_thenItIsANewScreen() {
        settle { execute(NavCommand.Root(Route.Contacts)) }

        settle { execute(NavCommand.Root(Route.Contacts)) }

        assertThat(stack).containsExactly(Route.Contacts)
        assertThat(closed).containsExactly(Route.Start, Route.Contacts)
    }

    @Test
    fun givenContacts_whenProfilePushedTwice_thenOneProfile() {
        settle { execute(NavCommand.Root(Route.Contacts)) }

        settle {
            execute(NavCommand.Push(Route.Profile))
            execute(NavCommand.Push(Route.Profile))
        }

        assertThat(stack).containsExactly(Route.Contacts, Route.Profile)
        assertThat(created.map { it.route }).containsExactly(Route.Start, Route.Contacts, Route.Profile)
    }

    @Test
    fun givenProfileOpen_whenItGoesBackTwice_thenContactsStays() {
        givenProfileOverContacts()

        settle {
            goBack(from = Route.Profile)
            goBack(from = Route.Profile)
        }

        assertThat(stack).containsExactly(Route.Contacts)
        assertThat(closed).containsExactly(Route.Start, Route.Profile)
    }

    @Test
    fun givenRegistrationOverLogin_whenAnotherScreenGoesBack_thenRegistrationStays() {
        settle { execute(NavCommand.Root(Route.Login)) }
        settle { execute(NavCommand.Push(Route.Registration)) }

        goBack(from = Route.Profile)

        assertThat(stack).containsExactly(Route.Login, Route.Registration)
    }

    @Test
    fun givenOneScreen_whenItGoesBack_thenItStays() {
        settle { execute(NavCommand.Root(Route.Contacts)) }

        goBack(from = Route.Contacts)

        assertThat(stack).containsExactly(Route.Contacts)
    }

    @Test
    fun givenContacts_whenProfileOpens_thenContactsIsNotClosed() {
        givenProfileOverContacts()

        assertThat(closed).containsExactly(Route.Start)
    }

    @Test
    fun givenEachChange_whenItSettles_thenOnSettledRunsOnce() {
        val before = settled

        givenProfileOverContacts()
        settle { goBack(from = Route.Profile) }

        assertThat(settled - before).isEqualTo(3)
    }

    @Test
    fun givenOneScreen_whenBackSwipe_thenItDoesNotBegin() {
        settle { execute(NavCommand.Root(Route.Contacts)) }

        assertThat(backSwipesBegin()).containsExactly(false, false)
    }

    @Test
    fun givenProfileOpen_whenBackSwipe_thenItBegins() {
        givenProfileOverContacts()

        assertThat(backSwipesBegin()).containsExactly(true, true)
    }
}
