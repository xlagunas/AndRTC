package cat.xlagunas.designsystem.platform

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * The Viv modal sheet. Platform seam: Android implementation (Material 3 `ModalBottomSheet`,
 * always fully expanded, with the default drag handle and scrim). iOS: a page sheet, with the
 * screen behind scaling back, "Cancel" on the left and the title centred. Becomes expect/actual
 * in #186.
 */
@Composable
fun VivSheet(
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    @OptIn(ExperimentalMaterial3Api::class)
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(modifier = Modifier.padding(PaddingValues(horizontal = 24.dp, vertical = 8.dp))) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}
