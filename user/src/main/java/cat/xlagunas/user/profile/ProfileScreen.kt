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
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cat.xlagunas.designsystem.components.VivAvatar
import cat.xlagunas.designsystem.icons.VivIcons
import cat.xlagunas.designsystem.platform.VivListRow
import cat.xlagunas.designsystem.platform.VivListSection
import cat.xlagunas.designsystem.platform.VivTopBar
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.user.R
import cat.xlagunas.user.User
import cat.xlagunas.core.R as CoreR

/**
 * The "You" screen: the logged-in user's avatar, name, `@username` and read-only details, with
 * "Log out" at the bottom. Nothing is editable. While [userState] is [ProfileUserState.Loading]
 * only the top bar and "Log out" are shown. "Log out" is disabled while [logoutState] is
 * [LogoutState.InProgress] so only one logout runs at a time.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ProfileScreen(
    userState: ProfileUserState,
    logoutState: LogoutState,
    onBack: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize().semantics { testTagsAsResourceId = true },
        topBar = {
            VivTopBar(
                title = stringResource(R.string.profile_title),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("profile_back")) {
                        Icon(VivIcons.ArrowBack, contentDescription = stringResource(R.string.profile_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                if (userState is ProfileUserState.Loaded) UserDetails(userState.user)
            }
            // Pinned below the scrolling details so it is always reachable.
            TextButton(
                onClick = onLogout,
                enabled = logoutState != LogoutState.InProgress,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().padding(16.dp).testTag("logout_button"),
            ) {
                Text(stringResource(R.string.profile_logout), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun UserDetails(user: User) {
    val fullName = listOf(user.firstName, user.lastName).filter { it.isNotBlank() }.joinToString(" ")
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        VivAvatar(name = fullName, key = user.username, size = 96.dp)
        Spacer(Modifier.height(8.dp))
        Text(
            text = fullName.ifEmpty { user.username },
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.testTag("profile_name"),
        )
        Text(
            text = stringResource(R.string.profile_username, user.username),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("profile_username"),
        )
    }
    VivListSection(title = stringResource(R.string.profile_details)) {
        DetailRow(stringResource(CoreR.string.hint_user_name), user.firstName, "profile_first_name")
        DetailRow(stringResource(CoreR.string.hint_user_last_name), user.lastName, "profile_last_name")
        DetailRow(stringResource(CoreR.string.hint_user_email), user.email, "profile_email")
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
            onBack = {},
            onLogout = {},
        )
    }
}
