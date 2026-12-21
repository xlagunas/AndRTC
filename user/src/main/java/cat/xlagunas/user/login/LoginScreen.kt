package cat.xlagunas.user.login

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cat.xlagunas.designsystem.brand.VivMark
import cat.xlagunas.designsystem.components.VivPrimaryButton
import cat.xlagunas.designsystem.components.VivTextField
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.hint_user_password
import cat.xlagunas.resources.hint_user_username
import cat.xlagunas.resources.login_button
import cat.xlagunas.resources.login_no_account_create
import cat.xlagunas.resources.login_password_required
import cat.xlagunas.resources.login_subtitle
import cat.xlagunas.resources.login_title
import cat.xlagunas.resources.login_username_required
import org.jetbrains.compose.resources.stringResource

/**
 * Log in screen. [state] is the current [LoginState]; the button is disabled while it is
 * [LoginState.Loading] so only one request is in flight. Empty fields show an inline error and
 * never reach [onLogin].
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun LoginScreen(
    state: LoginState,
    onLogin: (username: String, password: String) -> Unit,
    onCreateAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showErrors by rememberSaveable { mutableStateOf(false) }

    Surface(modifier = modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(32.dp))
            VivMark(modifier = Modifier.size(48.dp))
            Text(stringResource(Res.string.login_title), style = MaterialTheme.typography.displaySmall)
            Text(stringResource(Res.string.login_subtitle), style = MaterialTheme.typography.bodyLarge)
            VivTextField(
                value = username,
                onValueChange = { username = it },
                label = stringResource(Res.string.hint_user_username),
                error = if (showErrors && username.isBlank()) stringResource(Res.string.login_username_required) else null,
                modifier = Modifier.fillMaxWidth().testTag("login_username"),
            )
            VivTextField(
                value = password,
                onValueChange = { password = it },
                label = stringResource(Res.string.hint_user_password),
                error = if (showErrors && password.isEmpty()) stringResource(Res.string.login_password_required) else null,
                isPassword = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth().testTag("login_password"),
            )
            VivPrimaryButton(
                text = stringResource(Res.string.login_button),
                onClick = {
                    showErrors = true
                    if (username.isNotBlank() && password.isNotEmpty()) onLogin(username, password)
                },
                enabled = state != LoginState.Loading,
                modifier = Modifier.fillMaxWidth().testTag("login_button"),
            )
            TextButton(onClick = onCreateAccount, modifier = Modifier.testTag("login_create_account")) {
                Text(stringResource(Res.string.login_no_account_create))
            }
        }
    }
}

@Preview
@Composable
private fun LoginScreenPreview() {
    VivTheme { LoginScreen(state = LoginState.Idle, onLogin = { _, _ -> }, onCreateAccount = {}) }
}
