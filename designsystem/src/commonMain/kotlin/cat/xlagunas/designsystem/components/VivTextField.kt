package cat.xlagunas.designsystem.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cat.xlagunas.designsystem.theme.VivTheme

/** Outlined text field with an inline [error] message shown below it; [isPassword] masks the value. */
@Composable
fun VivTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    isPassword: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = if (error != null) modifier.semantics { error(error) } else modifier,
        enabled = enabled,
        label = { Text(label) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
        // Usernames, names, e-mails and passwords: the keyboard must not change what was typed.
        keyboardOptions = keyboardOptions.copy(autoCorrectEnabled = false),
        singleLine = singleLine,
        shape = RoundedCornerShape(12.dp),
    )
}

@Preview
@Composable
private fun VivTextFieldPreviewLight() {
    VivTheme(darkTheme = false) { Surface { TextFieldPreviewColumn() } }
}

@Preview
@Composable
private fun VivTextFieldPreviewDark() {
    VivTheme(darkTheme = true) { Surface { TextFieldPreviewColumn() } }
}

@Composable
private fun TextFieldPreviewColumn() {
    Column(Modifier.padding(16.dp)) {
        VivTextField("", {}, label = "Username", modifier = Modifier.fillMaxWidth())
        VivTextField("ada", {}, label = "Username", error = "Username is taken", modifier = Modifier.fillMaxWidth())
    }
}
