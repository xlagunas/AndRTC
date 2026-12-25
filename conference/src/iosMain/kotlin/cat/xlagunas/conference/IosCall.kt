package cat.xlagunas.conference

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.window.ComposeUIViewController
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cat.xlagunas.conference.di.IosConferenceDependencies
import cat.xlagunas.conference.di.IosConferenceGraph
import cat.xlagunas.conference.di.NativeCalls
import cat.xlagunas.conference.domain.CallTarget
import cat.xlagunas.conference.ui.CALL_MEDIA
import cat.xlagunas.conference.ui.CallPermissionGate
import cat.xlagunas.conference.ui.CallPermissions
import cat.xlagunas.conference.ui.CallScreen
import cat.xlagunas.conference.ui.ConferenceViewModel
import cat.xlagunas.conference.ui.PermissionsScreen
import cat.xlagunas.designsystem.theme.VivTheme
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.launch
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIModalPresentationFullScreen
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.UIViewController

/** A call on screen, whatever draws it. */
interface OpenCall {
    /** Shown over everything else. */
    val controller: UIViewController

    /** Ends whatever is still running and lets the camera and the microphone go. */
    fun close()
}

/**
 * One call on iOS, from the permissions to the end. It starts by itself as soon as the permissions let it, and
 * calls [onClosed] when there is nothing more to show.
 */
class IosCall(
    target: CallTarget,
    dependencies: IosConferenceDependencies,
    settings: ConferenceSettings,
    nativeCalls: NativeCalls,
    permissions: CallPermissions,
    onClosed: () -> Unit,
) : OpenCall {
    private val store = ViewModelStore()
    private val viewModel =
        ViewModelProvider.create(
            store,
            viewModelFactory {
                initializer {
                    createGraphFactory<IosConferenceGraph.Factory>().create(dependencies, target, settings, nativeCalls).viewModel
                }
            },
        )[ConferenceViewModel::class]
    private val gate = permissionGate(permissions, viewModel)

    override val controller: UIViewController =
        callController(viewModel, gate, onClosed).apply {
            modalPresentationStyle = UIModalPresentationFullScreen
            // The call is always dark; this also makes the status bar light.
            overrideUserInterfaceStyle = UIUserInterfaceStyle.UIUserInterfaceStyleDark
        }

    private val backToTheFront =
        NSNotificationCenter.defaultCenter.addObserverForName(
            UIApplicationDidBecomeActiveNotification,
            null,
            NSOperationQueue.mainQueue,
        ) { gate.check() }

    init {
        gate.check()
    }

    override fun close() {
        NSNotificationCenter.defaultCenter.removeObserver(backToTheFront)
        store.clear()
    }
}

// Outside IosCall, so that the lambdas do not hold it: it holds the screen, which holds them, and Kotlin cannot free a
// cycle that goes through UIKit.

private fun permissionGate(
    permissions: CallPermissions,
    viewModel: ConferenceViewModel,
) = CallPermissionGate(permissions) { viewModel.onStart(CALL_MEDIA) }

private fun callController(
    viewModel: ConferenceViewModel,
    gate: CallPermissionGate,
    onClosed: () -> Unit,
): UIViewController = ComposeUIViewController { IosCallContent(viewModel, gate, onClosed) }

/** The call and, while they are missing, the page that asks for the permissions on top of it. */
@Composable
internal fun IosCallContent(
    viewModel: ConferenceViewModel,
    gate: CallPermissionGate,
    onClosed: () -> Unit,
) {
    Box {
        CallScreen(viewModel, onClosed)
        val mode by gate.screen.collectAsStateWithLifecycle()
        val scope = rememberCoroutineScope()
        mode?.let {
            VivTheme { PermissionsScreen(it, onAllowAccess = { scope.launch { gate.allow() } }, onNotNow = onClosed) }
        }
    }
}
