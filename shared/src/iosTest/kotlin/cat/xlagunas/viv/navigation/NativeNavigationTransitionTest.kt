package cat.xlagunas.viv.navigation

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isGreaterThan
import assertk.assertions.isTrue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSDate
import platform.Foundation.NSRunLoop
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.Foundation.runUntilDate
import platform.UIKit.UINavigationController
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.UIKit.UINavigationControllerOperation
import platform.UIKit.UITransitionContextToViewKey
import platform.UIKit.UIViewController
import platform.UIKit.UIViewControllerAnimatedTransitioningProtocol
import platform.UIKit.UIViewControllerContextTransitioningProtocol
import platform.UIKit.UIViewControllerInteractiveTransitioningProtocol
import platform.UIKit.UIWindow
import platform.UIKit.transitionCoordinator
import platform.darwin.NSObject
import kotlin.test.Test
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** What happens while UIKit is still moving screens. [HeldTransitions] stops every movement halfway. */
@OptIn(ExperimentalForeignApi::class)
class NativeNavigationTransitionTest {
    private val created = mutableListOf<NativeScreen>()
    private val closed = mutableListOf<Route>()
    private var settled = 0
    private lateinit var navigation: NativeNavigation
    private lateinit var transitions: HeldTransitions
    private lateinit var scope: CoroutineScope

    private val stack: List<Route>
        get() = navigation.controller.viewControllers.map { shown -> created.single { it.controller == shown }.route }

    private fun transitionTest(
        hasContentSwipe: Boolean = true,
        test: () -> Unit,
    ) {
        navigation =
            NativeNavigation(
                createScreen = { route -> NativeScreen(route, UIViewController(), onClosed = { closed += route }).also { created += it } },
                onSettled = { settled++ },
                hasContentSwipe = hasContentSwipe,
            )
        transitions = HeldTransitions(checkNotNull(navigation.controller.delegate))
        navigation.controller.delegate = transitions
        val window = UIWindow(CGRectMake(0.0, 0.0, 390.0, 844.0))
        window.rootViewController = navigation.controller
        window.setHidden(false)
        scope = MainScope()
        try {
            launch(NavCommand.Root(Route.Contacts))
            await { stack == listOf(Route.Contacts) && closed == listOf(Route.Start) }
            closed.clear()
            test()
        } finally {
            scope.cancel()
            window.setHidden(true)
            window.rootViewController = null
        }
    }

    private fun launch(command: NavCommand) {
        scope.launch { navigation.execute(command) }
    }

    private fun runMainLoop(seconds: Double) = NSRunLoop.currentRunLoop.runUntilDate(NSDate.dateWithTimeIntervalSinceNow(seconds))

    private fun await(condition: () -> Boolean) {
        val start = TimeSource.Monotonic.markNow()
        while (!condition() && start.elapsedNow() < 5.seconds) runMainLoop(0.01)
        assertThat(condition(), "condition after 5 s, with the stack $stack").isTrue()
    }

    /** Long enough for a command that does not wait to have run. */
    private fun giveItTimeToRun() = runMainLoop(0.1)

    private fun startOpeningProfile() {
        launch(NavCommand.Push(Route.Profile))
        await { transitions.isMoving }
    }

    private fun givenProfileOpen() {
        startOpeningProfile()
        transitions.finish()
        await { navigation.controller.transitionCoordinator == null }
    }

    private fun startSwipe() {
        transitions.byFinger = true
        navigation.controller.popViewControllerAnimated(true)
        await { transitions.isMoving }
    }

    @Test
    fun givenProfileOpening_whenLoggedOut_thenLoginOpensAfterIt() =
        transitionTest {
            startOpeningProfile()

            launch(NavCommand.Root(Route.Login))
            giveItTimeToRun()
            assertThat(stack).containsExactly(Route.Contacts, Route.Profile)

            transitions.finish()
            await { stack == listOf(Route.Login) && transitions.isMoving }
            transitions.finish()
            await { closed.size == 2 }
            assertThat(closed.toSet()).isEqualTo(setOf(Route.Contacts, Route.Profile))
        }

    @Test
    fun givenProfileOpening_whenBackTapped_thenItClosesAfterOpening() =
        transitionTest {
            startOpeningProfile()

            scope.launch { navigation.goBack(from = Route.Profile) }
            giveItTimeToRun()
            assertThat(stack).containsExactly(Route.Contacts, Route.Profile)

            transitions.finish()
            await { stack == listOf(Route.Contacts) && transitions.isMoving }
            transitions.finish()
            await { closed == listOf(Route.Profile) }
        }

    @Test
    fun givenProfileOpening_whenPictureTappedAgainAndThenBack_thenItDoesNotOpenAgain() =
        transitionTest {
            startOpeningProfile()
            launch(NavCommand.Push(Route.Profile))
            giveItTimeToRun()

            transitions.finish()
            startSwipe()
            transitions.finish()

            await { closed == listOf(Route.Profile) }
            giveItTimeToRun()
            assertThat(stack).containsExactly(Route.Contacts)
            assertThat(created.count { it.route == Route.Profile }).isEqualTo(1)
        }

    @Test
    fun givenSwipe_whenGivenUp_thenProfileStaysAndSettles() =
        transitionTest {
            givenProfileOpen()
            startSwipe()
            val before = settled

            transitions.giveUp()

            await { settled > before }
            assertThat(settled).isGreaterThan(before)
            assertThat(stack).containsExactly(Route.Contacts, Route.Profile)
            assertThat(closed).isEmpty()
        }

    @Test
    fun givenFingerDown_whenLoggedOutAndSwipeGivenUp_thenLoginAndEachScreenClosedOnce() =
        transitionTest {
            givenProfileOpen()
            startSwipe()
            launch(NavCommand.Root(Route.Login))
            giveItTimeToRun()
            assertThat(created.map { it.route }).containsExactly(Route.Start, Route.Contacts, Route.Profile)

            transitions.giveUp()

            await { stack == listOf(Route.Login) && transitions.isMoving }
            transitions.finish()
            await { closed.size == 2 }
            assertThat(closed.toSet()).isEqualTo(setOf(Route.Contacts, Route.Profile))
        }

    @Test
    fun givenFingerDown_whenLoggedOutAndSwipeCompleted_thenLoginAndEachScreenClosedOnce() =
        transitionTest {
            givenProfileOpen()
            startSwipe()
            launch(NavCommand.Root(Route.Login))
            giveItTimeToRun()

            transitions.finish()

            await { stack == listOf(Route.Login) && transitions.isMoving }
            transitions.finish()
            await { closed.size == 2 }
            assertThat(closed).containsExactly(Route.Profile, Route.Contacts)
        }

    @Test
    fun givenProfileOpening_whenBackSwipe_thenItCatchesTheScreen() =
        transitionTest {
            startOpeningProfile()

            assertThat(backSwipeBegins()).isTrue()

            transitions.finish()
        }

    /** UIKit breaks the stack there. */
    @Test
    fun givenIosBefore26AndProfileOpening_whenBackSwipe_thenItWaitsForTheEnd() =
        transitionTest(hasContentSwipe = false) {
            startOpeningProfile()
            assertThat(backSwipeBegins()).isFalse()

            transitions.finish()
            await { navigation.controller.transitionCoordinator == null }

            assertThat(backSwipeBegins()).isTrue()
        }

    private fun backSwipeBegins(): Boolean {
        val recognizer = checkNotNull(navigation.controller.interactivePopGestureRecognizer)
        return checkNotNull(recognizer.delegate).gestureRecognizerShouldBegin(recognizer)
    }
}

/**
 * Real UIKit transitions that last until the test ends them. The animations of UIKit itself kill the test process.
 * Everything else goes to [delegate], the one that the app uses.
 */
private class HeldTransitions(
    private val delegate: UINavigationControllerDelegateProtocol,
) : NSObject(),
    UINavigationControllerDelegateProtocol,
    UIViewControllerAnimatedTransitioningProtocol,
    UIViewControllerInteractiveTransitioningProtocol {
    /** The next transition follows a finger, so it can be given up. */
    var byFinger = false

    private var context: UIViewControllerContextTransitioningProtocol? = null
    val isMoving get() = context != null

    fun finish() =
        end {
            if (it.isInteractive()) it.finishInteractiveTransition()
            it.completeTransition(true)
        }

    fun giveUp() =
        end {
            it.cancelInteractiveTransition()
            it.completeTransition(false)
        }

    private fun end(how: (UIViewControllerContextTransitioningProtocol) -> Unit) {
        val ending = checkNotNull(context) { "Nothing is moving" }
        context = null
        byFinger = false
        how(ending)
    }

    override fun animateTransition(transitionContext: UIViewControllerContextTransitioningProtocol) {
        transitionContext.viewForKey(UITransitionContextToViewKey)?.let(transitionContext.containerView::addSubview)
        context = transitionContext
    }

    override fun startInteractiveTransition(transitionContext: UIViewControllerContextTransitioningProtocol) =
        animateTransition(
            transitionContext,
        )

    override fun transitionDuration(transitionContext: UIViewControllerContextTransitioningProtocol?) = 0.3

    @ObjCSignatureOverride
    override fun navigationController(
        navigationController: UINavigationController,
        animationControllerForOperation: UINavigationControllerOperation,
        fromViewController: UIViewController,
        toViewController: UIViewController,
    ): UIViewControllerAnimatedTransitioningProtocol = this

    @ObjCSignatureOverride
    override fun navigationController(
        navigationController: UINavigationController,
        interactionControllerForAnimationController: UIViewControllerAnimatedTransitioningProtocol,
    ): UIViewControllerInteractiveTransitioningProtocol? = if (byFinger) this else null

    @ObjCSignatureOverride
    override fun navigationController(
        navigationController: UINavigationController,
        willShowViewController: UIViewController,
        animated: Boolean,
    ) = delegate.navigationController(navigationController, willShowViewController = willShowViewController, animated = animated)

    @ObjCSignatureOverride
    override fun navigationController(
        navigationController: UINavigationController,
        didShowViewController: UIViewController,
        animated: Boolean,
    ) = delegate.navigationController(navigationController, didShowViewController = didShowViewController, animated = animated)
}
