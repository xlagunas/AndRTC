package cat.xlagunas.viv.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import cat.xlagunas.contact.ui.ContactsHost
import cat.xlagunas.core.notification.NotificationPermission
import cat.xlagunas.designsystem.components.VivMessages
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.user.login.LoginHost
import cat.xlagunas.user.notifications.NotificationsHost
import cat.xlagunas.user.profile.ProfileHost
import cat.xlagunas.user.register.RegisterHost
import cat.xlagunas.user.social.SocialRegisterHost
import cat.xlagunas.user.social.SocialSignIn
import cat.xlagunas.viv.home.MainViewModel
import cat.xlagunas.viv.navigation.Route

/**
 * One whole screen of the app. How to move between them belongs to each platform, which gives every screen its
 * own ViewModelStoreOwner and all of them the same [messages], so a message outlives the screen that asked for it.
 * Without [signIn] no screen offers Google.
 */
@Composable
fun VivScreen(
    route: Route,
    viewModelFactory: ViewModelProvider.Factory,
    messages: VivMessages,
    permission: NotificationPermission,
    signIn: SocialSignIn?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    VivTheme {
        Surface(modifier = modifier.fillMaxSize()) {
            Box {
                when (route) {
                    Route.Start -> StartHost(viewModel(factory = viewModelFactory), permission)
                    Route.Login ->
                        LoginHost(
                            viewModel(factory = viewModelFactory),
                            viewModel(factory = viewModelFactory),
                            messages,
                            signIn,
                        )
                    Route.Registration ->
                        RegisterHost(
                            viewModel(factory = viewModelFactory),
                            viewModel(factory = viewModelFactory),
                            messages,
                            signIn,
                            onBack,
                        )
                    Route.SocialRegistration -> SocialRegisterHost(viewModel(factory = viewModelFactory), messages, signIn, onBack)
                    Route.Notifications -> NotificationsHost(viewModel(factory = viewModelFactory), permission)
                    Route.Contacts -> ContactsHost(viewModel(factory = viewModelFactory), viewModel(factory = viewModelFactory))
                    Route.Profile -> ProfileHost(viewModel(factory = viewModelFactory), messages, permission, signIn, onBack)
                }
                SnackbarHost(messages.hostState, modifier = Modifier.align(Alignment.BottomCenter).safeDrawingPadding())
            }
        }
    }
}

/** Blank: it only finds out which screen comes first. */
@Composable
private fun StartHost(
    viewModel: MainViewModel,
    permission: NotificationPermission,
) {
    LaunchedEffect(viewModel, permission) {
        // The first screen depends on it, and iOS only answers asynchronously.
        permission.refresh()
        viewModel.resolveStartDestination()
    }
}
