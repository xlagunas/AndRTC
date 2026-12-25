package cat.xlagunas.viv

import androidx.compose.material3.SnackbarHostState
import cat.xlagunas.core.persistence.db.iosSqlDriver
import cat.xlagunas.designsystem.components.VivMessages
import cat.xlagunas.designsystem.platform.useScreenPositionsForDragVelocity
import cat.xlagunas.designsystem.platform.vivBackgroundColor
import cat.xlagunas.viv.call.CallLauncher
import cat.xlagunas.viv.call.CallsUnavailable
import cat.xlagunas.viv.di.IosAppGraph
import cat.xlagunas.viv.logging.configureLogging
import cat.xlagunas.viv.navigation.CommandNavigator
import cat.xlagunas.viv.navigation.NativeNavigation
import cat.xlagunas.viv.notification.IosNotificationAccess
import cat.xlagunas.viv.ui.ComposeScreens
import cat.xlagunas.viv.ui.voiceOverState
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import platform.UIKit.UIViewController

/** The app that the Xcode project shows. Create one per process: it owns the database and the session. */
class VivIosApp(
    baseUrl: String,
    debug: Boolean,
) {
    private val notificationAccess = IosNotificationAccess()

    // The graph needs the navigator, and calling needs the graph: the launcher looks it up when it is used.
    private val navigator =
        CommandNavigator(
            CallLauncher { contactId, contactName, contactUsername, contactImageUrl ->
                CallsUnavailable(graph.appMessages).start(contactId, contactName, contactUsername, contactImageUrl)
            },
        )
    private val graph: IosAppGraph by lazy {
        createGraphFactory<IosAppGraph.Factory>().create(navigator, notificationAccess, iosSqlDriver("viv.db"), baseUrl)
    }

    init {
        configureLogging(debug)
        useScreenPositionsForDragVelocity()
    }

    private val scope = MainScope()
    private val navigation: NativeNavigation by lazy {
        val screens =
            ComposeScreens(
                viewModelFactory = graph.viewModelFactory,
                messages = VivMessages(SnackbarHostState(), scope),
                permission = notificationAccess,
                voiceOver = voiceOverState(),
                onBack = { route -> scope.launch { navigation.goBack(from = route) } },
            )
        NativeNavigation(screens::create, screens::onSettled, background = vivBackgroundColor()).also { native ->
            scope.launch { navigator.commands.collect(native::execute) }
        }
    }

    /** Always the same one, because the app has a single stack of screens. */
    fun viewController(): UIViewController = navigation.controller
}
