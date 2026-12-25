package cat.xlagunas.viv.navigation

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.coroutines.delay
import platform.Foundation.NSSelectorFromString
import platform.UIKit.UIColor
import platform.UIKit.UIGestureRecognizer
import platform.UIKit.UIGestureRecognizerDelegateProtocol
import platform.UIKit.UINavigationController
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.UIKit.UIViewController
import platform.UIKit.systemBackgroundColor
import platform.UIKit.transitionCoordinator
import platform.darwin.NSObject
import kotlin.time.Duration.Companion.milliseconds

/** A screen on the stack. [onClosed] runs once, when it has left the stack for good. */
class NativeScreen(
    val route: Route,
    val controller: UIViewController,
    val onClosed: () -> Unit,
)

/**
 * Moves between screens like any other iOS app: a UINavigationController that runs [NavCommand]s.
 * It knows nothing about what the screens draw. Call it from the main thread.
 *
 * [onSettled] runs whenever UIKit has finished moving screens, also when the person gives up a back swipe. It can
 * run more than once for the same movement. [hasContentSwipe] is false before iOS 26.
 */
class NativeNavigation(
    private val createScreen: (Route) -> NativeScreen,
    private val onSettled: () -> Unit = {},
    background: UIColor = UIColor.systemBackgroundColor,
    private val animated: Boolean = true,
    hasContentSwipe: Boolean = contentSwipeExists(),
) {
    val controller = UINavigationController()

    // The screens that are not closed yet: the ones on the stack, and the ones leaving it.
    private val screens = mutableListOf<NativeScreen>()

    // UIKit keeps its delegates weakly, so they need an owner.
    private val transitions = Transitions()
    private val backSwipe: BackSwipe

    init {
        controller.setNavigationBarHidden(true, animated = false)
        controller.delegate = transitions
        controller.setViewControllers(listOf(open(Route.Start)), animated = false)
        // Reading the view loads it: before, there are no recognisers.
        controller.view.backgroundColor = background
        backSwipe = BackSwipe(catchesMovingScreens = hasContentSwipe)
        controller.interactivePopGestureRecognizer?.delegate = backSwipe
        if (hasContentSwipe) controller.interactiveContentPopGestureRecognizer?.delegate = backSwipe
    }

    suspend fun execute(command: NavCommand) {
        // A second tap while the screen opens. After the wait it could already be closed, and would open again.
        if (command is NavCommand.Push && topRoute() == command.route) return
        awaitTransition()
        when (command) {
            is NavCommand.Root -> {
                // The blank screen of the start is not a place to come from.
                val leavesAScreen = topRoute() != Route.Start
                controller.setViewControllers(listOf(open(command.route)), animated = animated && leavesAScreen)
            }
            is NavCommand.Push ->
                if (topRoute() != command.route) controller.pushViewController(open(command.route), animated)
        }
    }

    /** Closes [from]. A second tap does nothing, because by then another screen is on top. */
    suspend fun goBack(from: Route) {
        awaitTransition()
        if (topRoute() == from) controller.popViewControllerAnimated(animated)
    }

    private fun open(route: Route): UIViewController = createScreen(route).also { screens += it }.controller

    private fun topRoute(): Route? = screens.firstOrNull { it.controller == controller.topViewController }?.route

    /**
     * UIKit drops or breaks a change made in the middle of another. It looks instead of asking to be told: UIKit
     * does not always accept a completion block, and then the app would never navigate again.
     */
    private suspend fun awaitTransition() {
        while (controller.transitionCoordinator != null) delay(16.milliseconds)
    }

    private fun closeScreensOutOfTheStack() {
        val stack = controller.viewControllers
        val gone = screens.filter { it.controller !in stack }
        screens -= gone.toSet()
        gone.forEach { it.onClosed() }
    }

    private inner class Transitions : NSObject(), UINavigationControllerDelegateProtocol {
        @ObjCSignatureOverride
        override fun navigationController(
            navigationController: UINavigationController,
            willShowViewController: UIViewController,
            animated: Boolean,
        ) {
            // UIKit does not always call didShowViewController when a back swipe is given up.
            navigationController.transitionCoordinator?.animateAlongsideTransition(null) { context ->
                if (context?.isCancelled() == true) onSettled()
            }
        }

        @ObjCSignatureOverride
        override fun navigationController(
            navigationController: UINavigationController,
            didShowViewController: UIViewController,
            animated: Boolean,
        ) {
            closeScreensOutOfTheStack()
            onSettled()
        }
    }

    /**
     * UIKit turns the back swipe off when the bar is hidden, unless its recognisers have another delegate.
     * Since iOS 26 a swipe [catchesMovingScreens]: it takes hold of a screen that is still opening. Before, a
     * swipe in the middle of a transition breaks the stack.
     */
    private inner class BackSwipe(private val catchesMovingScreens: Boolean) :
        NSObject(),
        UIGestureRecognizerDelegateProtocol {
        override fun gestureRecognizerShouldBegin(gestureRecognizer: UIGestureRecognizer): Boolean =
            controller.viewControllers.size > 1 && (catchesMovingScreens || controller.transitionCoordinator == null)
    }
}

/** iOS 26 added a back swipe that starts anywhere on the screen, and not only at the edge. */
@OptIn(ExperimentalForeignApi::class)
private fun contentSwipeExists(): Boolean =
    UINavigationController.instancesRespondToSelector(NSSelectorFromString("interactiveContentPopGestureRecognizer"))
