package cat.xlagunas.viv.navigation

import cat.xlagunas.core.navigation.Navigator
import cat.xlagunas.viv.call.CallLauncher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

sealed interface NavCommand {
    val route: Route

    /** Starts a fresh stack, so back never returns to a screen of the previous session. */
    data class Root(override val route: Route) : NavCommand

    data class Push(override val route: Route) : NavCommand
}

/** The [Navigator] of the shared screens: it only says where to go, and the platform runs its [commands]. */
class CommandNavigator(private val callLauncher: CallLauncher) : Navigator {
    // Unlimited: a ViewModel can navigate before anything is on screen, and nothing is lost.
    private val channel = Channel<NavCommand>(Channel.UNLIMITED)

    /** For a single collector: every command is delivered once. */
    val commands: Flow<NavCommand> = channel.receiveAsFlow()

    override fun startCall(
        contactId: Long,
        contactName: String,
        contactUsername: String,
        contactImageUrl: String?,
    ) = callLauncher.start(contactId, contactName, contactUsername, contactImageUrl)

    override fun navigateToContacts() = send(NavCommand.Root(Route.Contacts))

    override fun navigateToNotifications() = send(NavCommand.Root(Route.Notifications))

    override fun navigateToProfile() = send(NavCommand.Push(Route.Profile))

    override fun navigateToLogin() = send(NavCommand.Root(Route.Login))

    override fun navigateToRegistration() = send(NavCommand.Push(Route.Registration))

    override fun navigateToSocialRegistration() = send(NavCommand.Push(Route.SocialRegistration))

    private fun send(command: NavCommand) {
        channel.trySend(command)
    }
}
