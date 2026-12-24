package cat.xlagunas.user.notifications

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cat.xlagunas.designsystem.components.VivPrimaryButton
import cat.xlagunas.designsystem.components.VivSecondaryButton
import cat.xlagunas.designsystem.icons.VivIcons
import cat.xlagunas.designsystem.platform.exposeTestTags
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.notifications_allow
import cat.xlagunas.resources.notifications_explain
import cat.xlagunas.resources.notifications_not_now
import cat.xlagunas.resources.notifications_title
import org.jetbrains.compose.resources.stringResource

/**
 * Explains why Viv needs notifications before the system asks for them. The host makes the system
 * request in [onAllow]; whatever the answer, the person continues to contacts.
 */
@Composable
fun NotificationsScreen(
    onAllow: () -> Unit,
    onNotNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxSize().exposeTestTags().testTag("notifications_screen"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = VivIcons.Notifications,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(24.dp))
            Text(
                text = stringResource(Res.string.notifications_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(Res.string.notifications_explain),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(32.dp))
            VivPrimaryButton(
                text = stringResource(Res.string.notifications_allow),
                onClick = onAllow,
                modifier = Modifier.fillMaxWidth().testTag("notifications_allow_button"),
                live = true,
            )
            Spacer(Modifier.height(12.dp))
            VivSecondaryButton(
                text = stringResource(Res.string.notifications_not_now),
                onClick = onNotNow,
                modifier = Modifier.fillMaxWidth().testTag("notifications_not_now_button"),
            )
        }
    }
}

@Preview
@Composable
private fun NotificationsScreenPreview() {
    VivTheme { NotificationsScreen(onAllow = {}, onNotNow = {}) }
}
