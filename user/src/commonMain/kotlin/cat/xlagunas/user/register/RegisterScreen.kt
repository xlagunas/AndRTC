package cat.xlagunas.user.register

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cat.xlagunas.designsystem.brand.VivMark
import cat.xlagunas.designsystem.components.VivGoogleButton
import cat.xlagunas.designsystem.components.VivPrimaryButton
import cat.xlagunas.designsystem.components.VivTextField
import cat.xlagunas.designsystem.platform.exposeTestTags
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.hint_user_email
import cat.xlagunas.resources.hint_user_last_name
import cat.xlagunas.resources.hint_user_name
import cat.xlagunas.resources.hint_user_password
import cat.xlagunas.resources.hint_user_username
import cat.xlagunas.resources.register_back
import cat.xlagunas.resources.register_button
import cat.xlagunas.resources.register_email_invalid
import cat.xlagunas.resources.register_field_required
import cat.xlagunas.resources.register_subtitle
import cat.xlagunas.resources.register_title
import cat.xlagunas.resources.social_continue_google
import cat.xlagunas.user.social.OrDivider
import org.jetbrains.compose.resources.stringResource

/**
 * Register screen. [state] is the current [RegistrationState]; the button is disabled while it is
 * [RegistrationState.Loading]. An invalid form shows inline errors and never reaches [onRegister].
 * [onGoogle] adds "Continue with Google"; null hides it. While [googleBusy], registering is disabled.
 */
@Composable
fun RegisterScreen(
    state: RegistrationState,
    onRegister: (RegisterForm) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onGoogle: (() -> Unit)? = null,
    googleEnabled: Boolean = true,
    googleBusy: Boolean = false,
) {
    var username by rememberSaveable { mutableStateOf("") }
    var firstName by rememberSaveable { mutableStateOf("") }
    var lastName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showErrors by rememberSaveable { mutableStateOf(false) }

    val form = RegisterForm(username, firstName, lastName, email, password)
    val errors = if (showErrors) RegisterFormValidator.validate(form) else RegisterFormErrors()

    @Composable
    fun message(key: ErrorKey?) =
        when (key) {
            ErrorKey.Required -> stringResource(Res.string.register_field_required)
            ErrorKey.InvalidEmail -> stringResource(Res.string.register_email_invalid)
            null -> null
        }

    Surface(modifier = modifier.fillMaxSize().exposeTestTags()) {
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
            Text(stringResource(Res.string.register_title), style = MaterialTheme.typography.displaySmall)
            Text(stringResource(Res.string.register_subtitle), style = MaterialTheme.typography.bodyLarge)
            VivTextField(
                value = username,
                onValueChange = { username = it },
                label = stringResource(Res.string.hint_user_username),
                error = message(errors.username),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth().testTag("register_username"),
            )
            VivTextField(
                value = firstName,
                onValueChange = { firstName = it },
                label = stringResource(Res.string.hint_user_name),
                error = message(errors.firstName),
                keyboardOptions =
                    KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth().testTag("register_first_name"),
            )
            VivTextField(
                value = lastName,
                onValueChange = { lastName = it },
                label = stringResource(Res.string.hint_user_last_name),
                error = message(errors.lastName),
                keyboardOptions =
                    KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth().testTag("register_last_name"),
            )
            VivTextField(
                value = email,
                onValueChange = { email = it },
                label = stringResource(Res.string.hint_user_email),
                error = message(errors.email),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth().testTag("register_email"),
            )
            VivTextField(
                value = password,
                onValueChange = { password = it },
                label = stringResource(Res.string.hint_user_password),
                error = message(errors.password),
                isPassword = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth().testTag("register_password"),
            )
            VivPrimaryButton(
                text = stringResource(Res.string.register_button),
                onClick = {
                    showErrors = true
                    if (!RegisterFormValidator.validate(form).hasErrors) onRegister(form)
                },
                enabled = !googleBusy && state != RegistrationState.Loading,
                modifier = Modifier.fillMaxWidth().testTag("register_button"),
            )
            if (onGoogle != null) {
                OrDivider()
                VivGoogleButton(
                    text = stringResource(Res.string.social_continue_google),
                    onClick = onGoogle,
                    enabled = googleEnabled,
                    modifier = Modifier.fillMaxWidth().testTag("register_google"),
                )
            }
            TextButton(onClick = onBack, modifier = Modifier.testTag("register_back")) {
                Text(stringResource(Res.string.register_back))
            }
        }
    }
}

@Preview
@Composable
private fun RegisterScreenPreview() {
    VivTheme { RegisterScreen(state = RegistrationState.Idle, onRegister = {}, onBack = {}) }
}
