package cat.xlagunas.designsystem.platform

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * A group of list rows with an optional title. Platform seam: Android implementation (flat,
 * full-width rows under a small title). iOS: an inset grouped section (Settings style). Becomes
 * expect/actual in #186.
 */
@Composable
fun VivListSection(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (title != null) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        content()
    }
}

/**
 * A row of a [VivListSection]. Platform seam: Android implementation (Material 3 `ListItem` on a
 * transparent container, clickable only when [onClick] is set). iOS: an inset grouped row
 * (Settings style). Becomes expect/actual in #186.
 */
@Composable
fun VivListRow(
    headline: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    supportingModifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    ListItem(
        headlineContent = {
            Text(
                text = headline,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = if (onClick != null) modifier.clickable(onClick = onClick) else modifier,
        supportingContent =
            supporting?.let { text ->
                {
                    Text(
                        text = text,
                        modifier = supportingModifier,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
        leadingContent = leading,
        trailingContent = trailing,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}
