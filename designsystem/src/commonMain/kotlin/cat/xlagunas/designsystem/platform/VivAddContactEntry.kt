package cat.xlagunas.designsystem.platform

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * The entry point for adding a contact. Platform seam: Android implementation (Material 3
 * `ExtendedFloatingActionButton`). iOS: a `+` bar button. Becomes expect/actual in #186.
 */
@Composable
fun VivAddContactEntry(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.secondary,
        contentColor = MaterialTheme.colorScheme.onSecondary,
    ) {
        Icon(imageVector = Icons.Filled.Add, contentDescription = null)
        Text(text = text, modifier = Modifier.padding(start = 8.dp))
    }
}
