package cat.xlagunas.designsystem.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cat.xlagunas.designsystem.icons.VivIcons
import cat.xlagunas.designsystem.theme.VivTheme

/**
 * Single-line pill search field on `surfaceContainerHigh` with a leading search icon and, while
 * [value] is not empty, a clear button that calls [onValueChange] with `""`. When [onSearch] is
 * given the IME action is Search and invokes it; otherwise it is Done. [modifier] applies to the
 * editable text field node.
 */
@Composable
fun VivSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    clearContentDescription: String,
    modifier: Modifier = Modifier,
    onSearch: (() -> Unit)? = null,
) {
    val container = MaterialTheme.colorScheme.surfaceContainerHigh
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        singleLine = true,
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(imageVector = VivIcons.Search, contentDescription = null) },
        trailingIcon =
            if (value.isNotEmpty()) {
                {
                    IconButton(onClick = { onValueChange("") }) {
                        Icon(imageVector = VivIcons.Close, contentDescription = clearContentDescription)
                    }
                }
            } else {
                null
            },
        // People search for names and usernames, which the keyboard must not change.
        keyboardOptions =
            KeyboardOptions(
                autoCorrectEnabled = false,
                imeAction = if (onSearch != null) ImeAction.Search else ImeAction.Done,
            ),
        keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
        shape = RoundedCornerShape(percent = 50),
        colors =
            TextFieldDefaults.colors(
                focusedContainerColor = container,
                unfocusedContainerColor = container,
                disabledContainerColor = container,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
                focusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
    )
}

@Preview
@Composable
private fun VivSearchFieldPreviewLight() {
    VivTheme(darkTheme = false) { Surface { SearchFieldPreviewColumn() } }
}

@Preview
@Composable
private fun VivSearchFieldPreviewDark() {
    VivTheme(darkTheme = true) { Surface { SearchFieldPreviewColumn() } }
}

@Composable
private fun SearchFieldPreviewColumn() {
    Column(Modifier.padding(16.dp)) {
        VivSearchField("", {}, "Search contacts", "Clear search", modifier = Modifier.fillMaxWidth())
        VivSearchField("jor", {}, "Search contacts", "Clear search", modifier = Modifier.fillMaxWidth())
    }
}
