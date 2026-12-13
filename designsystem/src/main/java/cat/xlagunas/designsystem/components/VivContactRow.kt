package cat.xlagunas.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cat.xlagunas.designsystem.R
import cat.xlagunas.designsystem.icons.VivIcons
import cat.xlagunas.designsystem.platform.VivListRow
import cat.xlagunas.designsystem.theme.VivTheme

/**
 * A contact in the contact list: avatar, name, `@username` and a call button. A [pending] contact
 * shows [pendingText] instead of the username, is dimmed and has no call button. The row itself is
 * not clickable.
 */
@Composable
fun VivContactRow(
    name: String,
    username: String,
    onCallClick: () -> Unit,
    callContentDescription: String,
    modifier: Modifier = Modifier,
    pending: Boolean = false,
    pendingText: String = "",
    pendingTextModifier: Modifier = Modifier,
    callButtonModifier: Modifier = Modifier,
) {
    VivListRow(
        headline = name,
        supporting = if (pending) pendingText else stringResource(R.string.viv_username_handle, username),
        supportingModifier = if (pending) pendingTextModifier else Modifier,
        modifier = (if (pending) modifier.alpha(0.5f) else modifier).semantics(mergeDescendants = true) {},
        leading = { VivAvatar(name, username) },
        trailing =
            if (pending) {
                null
            } else {
                {
                    IconButton(onClick = onCallClick, modifier = callButtonModifier) {
                        Box(
                            modifier =
                                Modifier
                                    .size(32.dp)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = VivIcons.Videocam,
                                contentDescription = callContentDescription,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            },
    )
}

@Preview
@Composable
private fun VivContactRowPreviewLight() {
    VivTheme(darkTheme = false) { Surface { ContactRowPreviewColumn() } }
}

@Preview
@Composable
private fun VivContactRowPreviewDark() {
    VivTheme(darkTheme = true) { Surface { ContactRowPreviewColumn() } }
}

@Composable
private fun ContactRowPreviewColumn() {
    Column {
        // hardcoded-ok: preview sample
        VivContactRow("Ada Lovelace", "ada", {}, "Call Ada Lovelace")
        // hardcoded-ok: preview sample
        VivContactRow("Grace Hopper", "grace", {}, "Call Grace Hopper", pending = true, pendingText = "Waiting for reply")
    }
}
