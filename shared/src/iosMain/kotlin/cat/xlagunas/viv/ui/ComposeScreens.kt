package cat.xlagunas.viv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.ComposeUIViewController
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import cat.xlagunas.core.notification.NotificationPermission
import cat.xlagunas.designsystem.components.VivMessages
import cat.xlagunas.viv.navigation.NativeScreen
import cat.xlagunas.viv.navigation.Route
import platform.UIKit.UIViewController

/** Builds the shared screens for the native navigation: each one in its own view controller, made by [host]. */
class ComposeScreens(
    private val viewModelFactory: ViewModelProvider.Factory,
    private val messages: VivMessages,
    private val permission: NotificationPermission,
    private val onBack: (Route) -> Unit,
    private val host: (content: @Composable () -> Unit) -> UIViewController = { ComposeUIViewController(content = it) },
) {
    fun create(route: Route): NativeScreen {
        val viewModels = ScreenViewModels()
        val controller =
            host {
                // Compose can draw a closed screen once more, and would create its ViewModels again.
                if (!viewModels.closed) {
                    CompositionLocalProvider(LocalViewModelStoreOwner provides viewModels) {
                        VivScreen(route, viewModelFactory, messages, permission, onBack = { onBack(route) })
                    }
                }
            }
        return NativeScreen(route, controller, onClosed = viewModels::close)
    }

    /** UIKit has finished moving screens. */
    fun onSettled() = Unit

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
