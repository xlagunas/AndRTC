package cat.xlagunas.user.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cat.xlagunas.designsystem.components.VivAvatar
import cat.xlagunas.designsystem.components.VivGoogleButton
import cat.xlagunas.designsystem.icons.VivIcons
import cat.xlagunas.designsystem.platform.VivListRow
import cat.xlagunas.designsystem.platform.VivListSection
import cat.xlagunas.designsystem.platform.VivTopBar
import cat.xlagunas.designsystem.platform.exposeTestTags
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.hint_user_email
import cat.xlagunas.resources.hint_user_last_name
import cat.xlagunas.resources.hint_user_name
import cat.xlagunas.resources.profile_back
import cat.xlagunas.resources.profile_details
import cat.xlagunas.resources.profile_logout
import cat.xlagunas.resources.profile_notifications_off
import cat.xlagunas.resources.profile_notifications_off_hint
import cat.xlagunas.resources.profile_title
import cat.xlagunas.resources.profile_username
import cat.xlagunas.resources.social_link_google
import cat.xlagunas.user.User
import org.jetbrains.compose.resources.stringResource

/**
 * The "You" screen: the logged-in user's avatar, name, `@username` and read-only details, with
 * "Log out" at the bottom. Nothing is editable. While [userState] is [ProfileUserState.Loading]
 * only the top bar and "Log out" are shown. "Log out" is disabled while [logoutState] is
 * [LogoutState.InProgress] so only one logout runs at a time. While [notificationsOff], a row above
 * the details opens the system settings. "Link Google account", below the details, is disabled
 * while [linkState] is in progress.
 */
@Composable
fun ProfileScreen(
    userState: ProfileUserState,
    logoutState: LogoutState,
    notificationsOff: Boolean,
    onBack: () -> Unit,
    onLogout: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    modifier: Modifier = Modifier,
    linkState: LinkState = LinkState.Idle,
    onLinkGoogle: (() -> Unit)? = null,
) {
    Scaffold(
        modifier = modifier.fillMaxSize().exposeTestTags(),
        topBar = {
            VivTopBar(
                title = stringResource(Res.string.profile_title),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("profile_back")) {
                        Icon(VivIcons.ArrowBack, contentDescription = stringResource(Res.string.profile_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                if (userState is ProfileUserState.Loaded) {
                    UserDetails(userState.user, notificationsOff, onOpenNotificationSettings)
                    if (onLinkGoogle != null) {
                        // Also for accounts linked already: the backend does not say so.
                        VivGoogleButton(
                            text = stringResource(Res.string.social_link_google),
                            onClick = onLinkGoogle,
                            enabled = linkState.isReady() && logoutState != LogoutState.InProgress,
                            modifier = Modifier.fillMaxWidth().padding(16.dp).testTag("profile_link_google"),
                        )
                    }
                }
            }
            // Pinned below the scrolling details so it is always reachable.
            TextButton(
                onClick = onLogout,
                enabled = logoutState != LogoutState.InProgress,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().padding(16.dp).testTag("logout_button"),
            ) {
                Text(stringResource(Res.string.profile_logout), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun UserDetails(
    user: User,
    notificationsOff: Boolean,
    onOpenNotificationSettings: () -> Unit,
) {
    val fullName = listOf(user.firstName, user.lastName).filter { it.isNotBlank() }.joinToString(" ")
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        VivAvatar(name = fullName, key = user.username, size = 96.dp, imageUrl = user.imageUrl)
        Spacer(Modifier.height(8.dp))
        Text(
            text = fullName.ifEmpty { user.username },
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.testTag("profile_name"),
        )
        Text(
            text = stringResource(Res.string.profile_username, user.username),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("profile_username"),
        )
    }
    if (notificationsOff) {
        VivListRow(
            headline = stringResource(Res.string.profile_notifications_off),
            supporting = stringResource(Res.string.profile_notifications_off_hint),
            leading = { Icon(VivIcons.Notifications, contentDescription = null) },
            onClick = onOpenNotificationSettings,
            modifier = Modifier.testTag("profile_notifications_off"),
        )
    }
    VivListSection(title = stringResource(Res.string.profile_details)) {
        DetailRow(stringResource(Res.string.hint_user_name), user.firstName, "profile_first_name")
        DetailRow(stringResource(Res.string.hint_user_last_name), user.lastName, "profile_last_name")
        DetailRow(stringResource(Res.string.hint_user_email), user.email, "profile_email")
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    tag: String,
) {
    VivListRow(headline = value, supporting = label, modifier = Modifier.testTag(tag))
}

@Preview
@Composable
private fun ProfileScreenPreview() {
    VivTheme {
        ProfileScreen(
            userState =
                ProfileUserState.Loaded(
                    User(3, "anna", "Anna", "Puig", "anna@example.com", "", null),
                ),
            logoutState = LogoutState.Idle,
            notificationsOff = true,
            onBack = {},
            onLogout = {},
            onOpenNotificationSettings = {},
        )
    }
}
