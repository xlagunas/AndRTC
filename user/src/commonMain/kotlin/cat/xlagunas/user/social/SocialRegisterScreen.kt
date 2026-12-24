package cat.xlagunas.user.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cat.xlagunas.designsystem.components.VivAvatar
import cat.xlagunas.designsystem.components.VivPrimaryButton
import cat.xlagunas.designsystem.components.VivTextField
import cat.xlagunas.designsystem.icons.VivIcons
import cat.xlagunas.designsystem.platform.exposeTestTags
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.hint_user_last_name
import cat.xlagunas.resources.hint_user_name
import cat.xlagunas.resources.hint_user_username
import cat.xlagunas.resources.profile_back
import cat.xlagunas.resources.register_field_required
import cat.xlagunas.resources.social_account_changed
import cat.xlagunas.resources.social_create_account
import cat.xlagunas.resources.social_have_account
import cat.xlagunas.resources.social_last_name_hint
import cat.xlagunas.resources.social_register_title
import cat.xlagunas.resources.social_signed_in_as
import cat.xlagunas.resources.social_username_taken
import org.jetbrains.compose.resources.stringResource

/**
 * "Choose your username", prefilled with what Google told us. The email is not editable. The fields
 * keep the typed text until another account is picked. An empty username or first name shows an inline
 * error and never reaches [onRegister]; the last name can be empty.
 */
@Composable
fun SocialRegisterScreen(
    state: SocialRegisterUiState,
    onRegister: (SocialRegisterForm) -> Unit,
    onHaveAccount: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxSize().exposeTestTags()) {
        val suggestion = state.suggestion ?: return@Surface
        var username by rememberSaveable(suggestion.email) { mutableStateOf(suggestion.username) }
        var firstName by rememberSaveable(suggestion.email) { mutableStateOf(suggestion.firstName) }
        var lastName by rememberSaveable(suggestion.email) { mutableStateOf(suggestion.lastName) }
        var showErrors by rememberSaveable(suggestion.email) { mutableStateOf(false) }
        val busy =
            state.step is SocialLoginState.Working || state.step is SocialLoginState.RequestingCredential

        @Composable
        fun required(value: String) = if (showErrors && value.isBlank()) stringResource(Res.string.register_field_required) else null

        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("social_back")) {
                Icon(VivIcons.ArrowBack, contentDescription = stringResource(Res.string.profile_back))
            }
            VivAvatar(
                name = "${suggestion.firstName} ${suggestion.lastName}",
                key = suggestion.username,
                size = 96.dp,
                imageUrl = suggestion.imageUrl,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Text(stringResource(Res.string.social_register_title), style = MaterialTheme.typography.headlineMedium)
            Text(
                stringResource(Res.string.social_signed_in_as, suggestion.email),
                style = MaterialTheme.typography.bodyLarge,
            )
            if (state.accountChanged) {
                Text(
                    stringResource(Res.string.social_account_changed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Column {
                VivTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = stringResource(Res.string.hint_user_username),
                    error = required(username),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth().testTag("social_username"),
                )
                val proposed = state.proposedUsername
                if (proposed != null && proposed != username) {
                    TextButton(
                        onClick = { username = proposed },
                        modifier = Modifier.testTag("social_proposed_username"),
                    ) {
                        Text(stringResource(Res.string.social_username_taken, proposed))
                    }
                }
            }
            VivTextField(
                value = firstName,
                onValueChange = { firstName = it },
                label = stringResource(Res.string.hint_user_name),
                error = required(firstName),
                keyboardOptions =
                    KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth().testTag("social_first_name"),
            )
            Column {
                VivTextField(
                    value = lastName,
                    onValueChange = { lastName = it },
                    label = stringResource(Res.string.hint_user_last_name),
                    keyboardOptions =
                        KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth().testTag("social_last_name"),
                )
                Text(
                    stringResource(Res.string.social_last_name_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, top = 4.dp),
                )
            }
            VivPrimaryButton(
                text = stringResource(Res.string.social_create_account),
                onClick = {
                    showErrors = true
                    if (username.isNotBlank() && firstName.isNotBlank()) {
                        onRegister(SocialRegisterForm(username.trim(), firstName.trim(), lastName.trim()))
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().testTag("social_create"),
            )
            TextButton(
                onClick = onHaveAccount,
                enabled = state.step !is SocialLoginState.Working,
                modifier = Modifier.align(Alignment.CenterHorizontally).testTag("social_have_account"),
            ) {
                Text(stringResource(Res.string.social_have_account), textAlign = TextAlign.Center)
            }
        }
    }
}

@Preview
@Composable
private fun SocialRegisterScreenPreview() {
    VivTheme {
        SocialRegisterScreen(
            state =
                SocialRegisterUiState(
                    SocialSuggestion("anna", "Anna", "Puig", "anna@example.com", null),
                    proposedUsername = null,
                    step = SocialLoginState.Idle,
                    accountChanged = false,
                ),
            onRegister = {},
            onHaveAccount = {},
            onBack = {},
        )
    }
}
