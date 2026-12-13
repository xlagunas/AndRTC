package cat.xlagunas.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cat.xlagunas.designsystem.icons.VivIcons
import cat.xlagunas.designsystem.theme.VivTheme

/**
 * Centred placeholder for an empty list: an icon tile, [title], [message] and, when both
 * [actionText] and [onAction] are given, a live primary button ([actionButtonModifier] applies to it).
 */
@Composable
fun VivEmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    actionButtonModifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(start = 30.dp, end = 30.dp, top = 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
    ) {
        Box(
            modifier =
                Modifier
                    .size(84.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(26.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(text = title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionText != null && onAction != null) {
            Spacer(Modifier.height(24.dp))
            VivPrimaryButton(actionText, onAction, modifier = actionButtonModifier, live = true)
        }
    }
}

@Preview
@Composable
private fun VivEmptyStatePreviewLight() {
    VivTheme(darkTheme = false) { Surface { EmptyStatePreviewContent() } }
}

@Preview
@Composable
private fun VivEmptyStatePreviewDark() {
    VivTheme(darkTheme = true) { Surface { EmptyStatePreviewContent() } }
}

@Composable
private fun EmptyStatePreviewContent() {
    VivEmptyState(
        icon = VivIcons.PersonAdd,
        // hardcoded-ok: preview sample
        title = "No contacts yet",
        // hardcoded-ok: preview sample
        message = "Add someone by name or username to start calling.",
        // hardcoded-ok: preview sample
        actionText = "Add a contact",
        onAction = {},
    )
}
