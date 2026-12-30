package cat.xlagunas.viv

import androidx.compose.material3.SnackbarHostState
import cat.xlagunas.conference.ConferenceSettings
import cat.xlagunas.conference.IosCall
import cat.xlagunas.conference.IosCallPermissions
import cat.xlagunas.conference.di.NativeCalls
import cat.xlagunas.core.persistence.db.iosSqlDriver
import cat.xlagunas.designsystem.components.VivMessages
import cat.xlagunas.designsystem.platform.useScreenPositionsForDragVelocity
import cat.xlagunas.designsystem.platform.vivBackgroundColor
import cat.xlagunas.viv.call.IosCallLauncher
import cat.xlagunas.viv.di.IosAppGraph
import cat.xlagunas.viv.logging.configureLogging
import cat.xlagunas.viv.navigation.CommandNavigator
import cat.xlagunas.viv.navigation.NativeNavigation
import cat.xlagunas.viv.notification.IosNotificationAccess
import cat.xlagunas.viv.social.NativeGoogle
import cat.xlagunas.viv.social.NativeSocialSignIn
import cat.xlagunas.viv.ui.ComposeScreens
import cat.xlagunas.viv.ui.voiceOverState
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController

/** The app that the Xcode project shows. Create one per process: it owns the database and the session. */
class VivIosApp(
    baseUrl: String,
    websocketUrl: String,
    debug: Boolean,
    nativeCalls: NativeCalls,
    /** Null hides everything about Google. */
    nativeGoogle: NativeGoogle?,
) {
    private val notificationAccess = IosNotificationAccess()

    // The graph needs the navigator, and calling needs the graph and the navigation: both are looked up when used.
    private val calls =
        IosCallLauncher(
            presenter = { navigation.controller },
            createCall = { target, onClosed ->
                IosCall(target, graph, ConferenceSettings(websocketUrl), nativeCalls, IosCallPermissions(), onClosed)
            },
            keepAwake = { UIApplication.sharedApplication.idleTimerDisabled = it },
        )
    private val navigator = CommandNavigator(calls)
    private val graph: IosAppGraph by lazy {
        createGraphFactory<IosAppGraph.Factory>().create(navigator, notificationAccess, iosSqlDriver("viv.db"), baseUrl, nativeGoogle)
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
                signIn = nativeGoogle?.let { NativeSocialSignIn(it, graph.dispatchers) { screenInFront() } },
                voiceOver = voiceOverState(),
                onBack = { route -> scope.launch { navigation.goBack(from = route) } },
            )
        NativeNavigation(screens::create, screens::onSettled, background = vivBackgroundColor()).also { native ->
            scope.launch { navigator.commands.collect(native::execute) }
        }
    }

    private fun screenInFront(): UIViewController =
        generateSequence<UIViewController>(navigation.controller) { it.presentedViewController }.last()

    /** Always the same one, because the app has a single stack of screens. */
    fun viewController(): UIViewController = navigation.controller

    /** Joins a call from its room, without waiting for the push that would announce it. */
    fun joinRoom(roomId: String) = calls.join(roomId)
}
