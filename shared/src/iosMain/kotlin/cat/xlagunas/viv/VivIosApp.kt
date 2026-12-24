package cat.xlagunas.viv

import androidx.compose.ui.window.ComposeUIViewController
import cat.xlagunas.core.persistence.db.iosSqlDriver
import cat.xlagunas.designsystem.platform.useScreenPositionsForDragVelocity
import cat.xlagunas.viv.call.CallLauncher
import cat.xlagunas.viv.call.CallsUnavailable
import cat.xlagunas.viv.di.IosAppGraph
import cat.xlagunas.viv.logging.configureLogging
import cat.xlagunas.viv.navigation.ComposeNavigator
import cat.xlagunas.viv.notification.IosNotificationAccess
import cat.xlagunas.viv.ui.VivApp
import dev.zacsweers.metro.createGraphFactory
import platform.UIKit.UIViewController

/** The app that the Xcode project shows. Create one per process: it owns the database and the session. */
class VivIosApp(
    baseUrl: String,
    debug: Boolean,
) {
    private val notificationAccess = IosNotificationAccess()

    // The graph needs the navigator, and calling needs the graph: the launcher looks it up when it is used.
    private val navigator =
        ComposeNavigator(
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

    fun viewController(): UIViewController =
        ComposeUIViewController {
            VivApp(navigator, graph.viewModelFactory, notificationAccess)
        }
}
