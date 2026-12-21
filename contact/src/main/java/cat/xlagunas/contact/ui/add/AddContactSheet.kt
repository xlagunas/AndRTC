package cat.xlagunas.contact.ui.add

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cat.xlagunas.contact.domain.Friend
import cat.xlagunas.contact.ui.ActionFailedSnackbar
import cat.xlagunas.contact.ui.ActionState
import cat.xlagunas.designsystem.components.VivAvatar
import cat.xlagunas.designsystem.components.VivPrimaryButton
import cat.xlagunas.designsystem.components.VivSearchField
import cat.xlagunas.designsystem.components.VivSecondaryButton
import cat.xlagunas.designsystem.platform.VivListRow
import cat.xlagunas.designsystem.platform.VivSheet
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.add_contact_add
import cat.xlagunas.resources.add_contact_already_contact
import cat.xlagunas.resources.add_contact_error_add
import cat.xlagunas.resources.add_contact_error_search
import cat.xlagunas.resources.add_contact_no_results
import cat.xlagunas.resources.add_contact_search_placeholder
import cat.xlagunas.resources.add_contact_sent
import cat.xlagunas.resources.add_contact_title
import cat.xlagunas.resources.contacts_search_clear
import org.jetbrains.compose.resources.stringResource

/**
 * The Add contact sheet: a search by name or username (run with the keyboard's search action) and
 * its results, each offering "Add", "Sent" (disabled) or "Already a contact". "Add" is disabled
 * while that request is in flight. A failed search or add shows an indefinite snackbar inside the
 * sheet; [onErrorHandled] gets `true` when the user retries and `false` when dismissed.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun AddContactSheet(
    query: String,
    searchState: AddContactSearchState,
    actionState: ActionState<AddContactAction>,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onAdd: (Friend) -> Unit,
    onErrorHandled: (retry: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val hostState = remember { SnackbarHostState() }
    ActionFailedSnackbar(
        hostState = hostState,
        failedMessage =
            when ((actionState as? ActionState.Failed)?.action) {
                null -> null
                is AddContactAction.Search -> stringResource(Res.string.add_contact_error_search)
                is AddContactAction.Add -> stringResource(Res.string.add_contact_error_add)
            },
        actionState = actionState,
        onErrorHandled = onErrorHandled,
    )
    VivSheet(onDismissRequest = onDismiss, title = stringResource(Res.string.add_contact_title)) {
        Column(modifier = Modifier.semantics { testTagsAsResourceId = true }.testTag("add_contact_sheet")) {
            VivSearchField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = stringResource(Res.string.add_contact_search_placeholder),
                clearContentDescription = stringResource(Res.string.contacts_search_clear),
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp).testTag("add_contact_search"),
                onSearch = onSearch,
            )
            when (searchState) {
                AddContactSearchState.Idle -> Unit
                AddContactSearchState.Loading ->
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.testTag("add_contact_loading"))
                    }
                is AddContactSearchState.Results ->
                    if (searchState.results.isEmpty()) {
                        Text(
                            text = stringResource(Res.string.add_contact_no_results),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(24.dp).testTag("add_contact_no_results"),
                        )
                    } else {
                        LazyColumn(modifier = Modifier.weight(1f, fill = false).testTag("add_contact_results")) {
                            items(searchState.results, key = { it.friend.friendId }) { result ->
                                ResultRow(result, actionState, onAdd)
                            }
                        }
                    }
            }
            SnackbarHost(hostState, Modifier.testTag("add_contact_snackbar")) { Snackbar(it) }
        }
    }
}

@Composable
private fun ResultRow(
    result: SearchResult,
    actionState: ActionState<AddContactAction>,
    onAdd: (Friend) -> Unit,
) {
    val friend = result.friend
    VivListRow(
        headline = friend.name,
        supporting = "@${friend.username}",
        leading = { VivAvatar(friend.name, friend.username) },
        modifier = Modifier.testTag("add_result_${friend.username}"),
        trailing = {
            when (result.status) {
                SearchResultStatus.Add ->
                    VivPrimaryButton(
                        text = stringResource(Res.string.add_contact_add),
                        onClick = { onAdd(friend) },
                        modifier = Modifier.testTag("add_friend_button"),
                        enabled = actionState != ActionState.InProgress(AddContactAction.Add(friend)),
                    )
                SearchResultStatus.Sent ->
                    VivSecondaryButton(
                        text = stringResource(Res.string.add_contact_sent),
                        onClick = {},
                        modifier = Modifier.testTag("request_sent_label"),
                        enabled = false,
                    )
                SearchResultStatus.AlreadyContact ->
                    Text(
                        text = stringResource(Res.string.add_contact_already_contact),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("already_contact_label"),
                    )
            }
        },
    )
}

@Preview
@Composable
private fun AddContactSheetPreviewLight() {
    VivTheme(darkTheme = false) { Surface { AddContactSheetPreviewContent() } }
}

@Preview
@Composable
private fun AddContactSheetPreviewDark() {
    VivTheme(darkTheme = true) { Surface { AddContactSheetPreviewContent() } }
}

@Composable
private fun AddContactSheetPreviewContent() {
    AddContactSheet(
        query = "jor",
        searchState =
            AddContactSearchState.Results(
                listOf(
                    SearchResult(Friend(20, "jordi.v", "Jordi Vila", "", "jv@example.com", "NONE"), SearchResultStatus.Add),
                    SearchResult(Friend(12, "jordina", "Jordina", "", "jordina@example.com", "REQUESTED"), SearchResultStatus.Sent),
                    SearchResult(Friend(10, "jordi", "Jordi", "", "jordi@example.com", "ACCEPTED"), SearchResultStatus.AlreadyContact),
                ),
            ),
        actionState = ActionState.Idle,
        onQueryChange = {},
        onSearch = {},
        onAdd = {},
        onErrorHandled = {},
        onDismiss = {},
    )
}
