package cat.xlagunas.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cat.xlagunas.designsystem.R
import cat.xlagunas.designsystem.icons.VivIcons
import cat.xlagunas.designsystem.theme.VivTheme

/** A pending friend request: who sent it, with a reject icon button and an accept button. */
@Composable
fun VivRequestCard(
    name: String,
    username: String,
    acceptText: String,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    rejectContentDescription: String,
    modifier: Modifier = Modifier,
    acceptButtonModifier: Modifier = Modifier,
    rejectButtonModifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                VivAvatar(name, username)
                Column(Modifier.weight(1f)) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.viv_username_handle, username),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(onClick = onReject, modifier = rejectButtonModifier) {
                    Icon(imageVector = VivIcons.Close, contentDescription = rejectContentDescription)
                }
                VivPrimaryButton(
                    text = acceptText,
                    onClick = onAccept,
                    modifier = acceptButtonModifier.heightIn(max = 36.dp),
                )
            }
        }
    }
}

@Preview
@Composable
private fun VivRequestCardPreviewLight() {
    VivTheme(darkTheme = false) { VivRequestCard("Alan Turing", "alan", "Accept", {}, {}, "Reject request") }
}

@Preview
@Composable
private fun VivRequestCardPreviewDark() {
    VivTheme(darkTheme = true) { VivRequestCard("Alan Turing", "alan", "Accept", {}, {}, "Reject request") }
}
