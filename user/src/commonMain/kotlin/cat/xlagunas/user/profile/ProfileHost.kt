package cat.xlagunas.user.profile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import cat.xlagunas.core.notification.NotificationPermission
import cat.xlagunas.designsystem.components.VivMessages
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.logout_error
import cat.xlagunas.resources.retry
import cat.xlagunas.resources.social_linked
import cat.xlagunas.user.social.SocialSignIn
import cat.xlagunas.user.social.SocialSignInEffect
import cat.xlagunas.user.social.linkMessage
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

/** Connects [ProfileScreen] to its ViewModel. Without [signIn] it offers no Google. */
@Composable
fun ProfileHost(
    viewModel: ProfileViewModel,
    messages: VivMessages,
    permission: NotificationPermission,
    signIn: SocialSignIn?,
    onBack: () -> Unit,
) {
    val userState by viewModel.user.collectAsStateWithLifecycle()
    val logoutState by viewModel.logoutState.collectAsStateWithLifecycle()
    val notificationsOff by viewModel.notificationsOff.collectAsStateWithLifecycle()
    val linkState by viewModel.linkState.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    LaunchedEffect(viewModel, permission, lifecycle) {
        // Also when the person comes back from the system settings.
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            permission.refresh()
            viewModel.refreshNotifications()
        }
    }
    LaunchedEffect(logoutState) {
        // The last error says nothing about this attempt, and must not follow the person to Log in.
        if (logoutState == LogoutState.InProgress) messages.dismiss()
        if (logoutState != LogoutState.Error) return@LaunchedEffect
        messages.show(
            actionLabel = { getString(Res.string.retry) },
            onAction = viewModel::logout,
        ) { getString(Res.string.logout_error) }
        viewModel.onLogoutErrorShown()
    }
    if (signIn != null) {
        SocialSignInEffect(
            nonce = (linkState as? LinkState.RequestingCredential)?.nonce,
            signIn = signIn,
            onCredential = viewModel::onCredential,
            onFailure = viewModel::onSignInFailure,
        )
    }
    LaunchedEffect(linkState) {
        val message =
            when (val current = linkState) {
                LinkState.Linked -> Res.string.social_linked
                is LinkState.Failed -> current.reason.linkMessage()
                // Both: a fast answer skips the first.
                LinkState.Working, is LinkState.RequestingCredential -> {
                    messages.dismiss()
                    return@LaunchedEffect
                }
                LinkState.Idle -> return@LaunchedEffect
            }
        messages.show { getString(message) }
        viewModel.onLinkResultShown()
    }
    ProfileScreen(
        userState = userState,
        logoutState = logoutState,
        notificationsOff = notificationsOff,
        onBack = onBack,
        onLogout = viewModel::logout,
        onOpenNotificationSettings = {
            // iOS shows no switch in its settings until the app has asked once.
            if (viewModel.canAskForNotifications()) {
                scope.launch {
                    permission.request()
                    viewModel.refreshNotifications()
                }
            } else {
                permission.openSettings()
            }
        },
        linkState = linkState,
        onLinkGoogle = if (signIn != null) viewModel::linkGoogle else null,
    )
}
