package cat.xlagunas.viv.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import cat.xlagunas.contact.ui.ContactsHost
import cat.xlagunas.core.notification.NotificationPermission
import cat.xlagunas.designsystem.components.VivMessages
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.user.login.LoginHost
import cat.xlagunas.user.notifications.NotificationsHost
import cat.xlagunas.user.profile.ProfileHost
import cat.xlagunas.user.register.RegisterHost
import cat.xlagunas.viv.home.MainViewModel
import cat.xlagunas.viv.navigation.ComposeNavigator
import cat.xlagunas.viv.navigation.Route
import cat.xlagunas.viv.navigation.execute
import cat.xlagunas.viv.navigation.goBack

/** The shared Compose UI: every screen, and the navigation between them. */
@Composable
fun VivApp(
    navigator: ComposeNavigator,
    viewModelFactory: ViewModelProvider.Factory,
    permission: NotificationPermission,
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val messages = remember { VivMessages(SnackbarHostState(), scope) }
    val mainViewModel = viewModel<MainViewModel>(factory = viewModelFactory)
    VivTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box {
                NavHost(navController, startDestination = Route.Start) {
                    composable<Route.Start> {
                        LaunchedEffect(Unit) {
                            // The first screen depends on it, and iOS only answers asynchronously.
                            permission.refresh()
                            mainViewModel.resolveStartDestination()
                        }
                    }
                    composable<Route.Login> {
                        LoginHost(viewModel(factory = viewModelFactory), messages)
                    }
                    composable<Route.Registration> {
                        RegisterHost(viewModel(factory = viewModelFactory), messages, onBack = navController::goBack)
                    }
                    composable<Route.Notifications> {
                        NotificationsHost(viewModel(factory = viewModelFactory), permission)
                    }
                    composable<Route.Contacts> {
                        ContactsHost(viewModel(factory = viewModelFactory), viewModel(factory = viewModelFactory))
                    }
                    composable<Route.Profile> {
                        ProfileHost(viewModel(factory = viewModelFactory), messages, permission, onBack = navController::goBack)
                    }
                }
                SnackbarHost(messages.hostState, modifier = Modifier.align(Alignment.BottomCenter).safeDrawingPadding())
            }
        }
    }
    // After the NavHost, which gives the controller its graph.
    LaunchedEffect(navController, navigator) {
        navigator.commands.collect(navController::execute)
    }
}
