package cat.xlagunas.conference.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cat.xlagunas.designsystem.components.VivPrimaryButton
import cat.xlagunas.designsystem.components.VivSecondaryButton
import cat.xlagunas.designsystem.icons.VivIcons
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.conference_permissions_allow
import cat.xlagunas.resources.conference_permissions_explain
import cat.xlagunas.resources.conference_permissions_not_now
import cat.xlagunas.resources.conference_permissions_open_settings
import cat.xlagunas.resources.conference_permissions_settings_explain
import cat.xlagunas.resources.conference_permissions_title
import org.jetbrains.compose.resources.stringResource

/**
 * Full-screen page that asks for camera and microphone access. In [PermissionsScreenMode.Settings]
 * the primary button reads "Open settings"; both modes call [onAllowAccess] and the host decides
 * whether that requests the permissions again or opens the app settings.
 */
@Composable
internal fun PermissionsScreen(
    mode: PermissionsScreenMode,
    onAllowAccess: () -> Unit,
    onNotNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PermissionsScreenContent(
        title = stringResource(Res.string.conference_permissions_title),
        body =
            when (mode) {
                PermissionsScreenMode.Explain -> stringResource(Res.string.conference_permissions_explain)
                PermissionsScreenMode.Settings -> stringResource(Res.string.conference_permissions_settings_explain)
            },
        allowText =
            when (mode) {
                PermissionsScreenMode.Explain -> stringResource(Res.string.conference_permissions_allow)
                PermissionsScreenMode.Settings -> stringResource(Res.string.conference_permissions_open_settings)
            },
        notNowText = stringResource(Res.string.conference_permissions_not_now),
        onAllowAccess = onAllowAccess,
        onNotNow = onNotNow,
        modifier = modifier,
    )
}

/**
 * The permissions page with its copy already resolved. Robolectric cannot read the resources of
 * this dynamic feature module, so the screenshot tests render this with the English copy.
 */
@Composable
internal fun PermissionsScreenContent(
    title: String,
    body: String,
    allowText: String,
    notNowText: String,
    onAllowAccess: () -> Unit,
    onNotNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier =
            modifier
                .fillMaxSize()
                .semantics { testTagsAsResourceId = true }
                .testTag("permissions_screen"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Icon(
                    imageVector = VivIcons.Videocam,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
                Icon(
                    imageVector = VivIcons.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(32.dp))
            VivPrimaryButton(
                text = allowText,
                onClick = onAllowAccess,
                modifier = Modifier.fillMaxWidth().testTag("permissions_allow_button"),
                live = true,
            )
            Spacer(Modifier.height(12.dp))
            VivSecondaryButton(
                text = notNowText,
                onClick = onNotNow,
                modifier = Modifier.fillMaxWidth().testTag("permissions_not_now_button"),
            )
        }
    }
}

@Preview
@Composable
private fun PermissionsScreenExplainPreview() {
    VivTheme(darkTheme = false) {
        PermissionsScreen(mode = PermissionsScreenMode.Explain, onAllowAccess = {}, onNotNow = {})
    }
}

@Preview
@Composable
private fun PermissionsScreenSettingsPreview() {
    VivTheme(darkTheme = false) {
        PermissionsScreen(mode = PermissionsScreenMode.Settings, onAllowAccess = {}, onNotNow = {})
    }
}
