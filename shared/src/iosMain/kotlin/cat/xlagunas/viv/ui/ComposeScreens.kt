package cat.xlagunas.viv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.ComposeUIViewController
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import cat.xlagunas.core.notification.NotificationPermission
import cat.xlagunas.designsystem.components.VivMessages
import cat.xlagunas.user.social.SocialSignIn
import cat.xlagunas.viv.navigation.NativeScreen
import cat.xlagunas.viv.navigation.Route
import platform.UIKit.UIViewController

/** Nobody reads it: changing it is what makes Compose work out the accessibility positions again. */
private val Transitions = SemanticsPropertyKey<Int>("Transitions")

/** Builds the shared screens for the native navigation: each one in its own view controller, made by [host]. */
class ComposeScreens(
    private val viewModelFactory: ViewModelProvider.Factory,
    private val messages: VivMessages,
    private val permission: NotificationPermission,
    private val signIn: SocialSignIn?,
    private val voiceOver: State<Boolean>,
    private val onBack: (Route) -> Unit,
    private val host: (content: @Composable () -> Unit) -> UIViewController = { ComposeUIViewController(content = it) },
) {
    private val transitions = mutableIntStateOf(0)

    fun create(route: Route): NativeScreen {
        val viewModels = ScreenViewModels()
        val controller =
            host {
                // Compose can draw a closed screen once more, and would create its ViewModels again.
                if (!viewModels.closed) {
                    CompositionLocalProvider(LocalViewModelStoreOwner provides viewModels) {
                        VoiceOverBack(onBack = { onBack(route) })
                        VivScreen(
                            route,
                            viewModelFactory,
                            messages,
                            permission,
                            signIn,
                            onBack = { onBack(route) },
                            modifier = Modifier.semantics { this[Transitions] = transitions.intValue },
                        )
                    }
                }
            }
        return NativeScreen(route, controller, onClosed = viewModels::close)
    }

    /**
     * The two-finger scrub of VoiceOver. Compose answers it itself, so UIKit never hears about it, and without a
     * handler it does nothing. Only while VoiceOver is on: a handler also turns on a back swipe of Compose, which
     * would fight with the one of UIKit.
     */
    @Composable
    private fun VoiceOverBack(onBack: () -> Unit) =
        NavigationBackHandler(
            state = rememberNavigationEventState(NavigationEventInfo.None),
            isBackEnabled = voiceOver.value,
            onBackCompleted = onBack,
        )

    /**
     * UIKit has finished moving screens. Compose keeps where everything is in the window for accessibility, and
     * only works it out again when its semantics change: without this, VoiceOver would go on finding a screen
     * where it was in the middle of the transition.
     */
    fun onSettled() {
        transitions.intValue++
    }

    /**
     * Compose has a store for each controller, but it only clears it when the garbage collector frees the
     * controller. Until then a closed screen would go on reading the database, even after logging out.
     */
    private class ScreenViewModels : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
        var closed by mutableStateOf(false)
            private set

        fun close() {
            closed = true
            viewModelStore.clear()
        }
    }
}
