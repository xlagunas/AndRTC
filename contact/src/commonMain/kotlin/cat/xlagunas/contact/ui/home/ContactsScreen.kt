package cat.xlagunas.contact.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cat.xlagunas.contact.domain.Friend
import cat.xlagunas.contact.ui.ActionFailedSnackbar
import cat.xlagunas.contact.ui.ActionState
import cat.xlagunas.contact.ui.ContactListState
import cat.xlagunas.core.message.AppMessage
import cat.xlagunas.designsystem.components.VivBadge
import cat.xlagunas.designsystem.components.VivContactRow
import cat.xlagunas.designsystem.components.VivEmptyState
import cat.xlagunas.designsystem.components.VivHomeTopBar
import cat.xlagunas.designsystem.components.VivRequestCard
import cat.xlagunas.designsystem.components.VivSearchField
import cat.xlagunas.designsystem.icons.VivIcons
import cat.xlagunas.designsystem.platform.VivAddContactEntry
import cat.xlagunas.designsystem.platform.exposeTestTags
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.app_name
import cat.xlagunas.resources.contacts_accept
import cat.xlagunas.resources.contacts_add_contact
import cat.xlagunas.resources.contacts_call_description
import cat.xlagunas.resources.contacts_calls_unavailable
import cat.xlagunas.resources.contacts_empty_action
import cat.xlagunas.resources.contacts_empty_message
import cat.xlagunas.resources.contacts_empty_title
import cat.xlagunas.resources.contacts_error_accept
import cat.xlagunas.resources.contacts_error_message
import cat.xlagunas.resources.contacts_error_refresh
import cat.xlagunas.resources.contacts_error_reject
import cat.xlagunas.resources.contacts_error_title
import cat.xlagunas.resources.contacts_no_matches
import cat.xlagunas.resources.contacts_open_profile
import cat.xlagunas.resources.contacts_reject_description
import cat.xlagunas.resources.contacts_requests_title
import cat.xlagunas.resources.contacts_search_clear
import cat.xlagunas.resources.contacts_search_placeholder
import cat.xlagunas.resources.contacts_waiting_for_reply
import cat.xlagunas.resources.contacts_welcome_back
import cat.xlagunas.resources.social_linked
import cat.xlagunas.resources.social_not_linked
import org.jetbrains.compose.resources.stringResource

/**
 * The contacts home: top bar with the user's avatar (opens You), a search field that filters the
 * contacts list, the incoming friend requests (only when there are any) and the contacts, with the
 * Add contact entry as a FAB. A [ActionState.Failed] action shows an indefinite snackbar with
 * "Try again"; [onErrorHandled] gets `true` when the user retries and `false` when dismissed.
 * A [message] posted by another screen (the login welcome) shows in a short snackbar, which the
 * Scaffold places above the FAB; [onMessageShown] gets it once it timed out, was dismissed or the
 * screen left composition while showing it.
 */
@Composable
fun ContactsScreen(
    listState: ContactListState,
    query: String,
    currentUser: CurrentUser?,
    actionState: ActionState<ContactAction>,
    message: AppMessage?,
    onQueryChange: (String) -> Unit,
    onAccept: (Friend) -> Unit,
    onReject: (Friend) -> Unit,
    onCall: (Friend) -> Unit,
    onAddContact: () -> Unit,
    onOpenProfile: () -> Unit,
    onErrorHandled: (retry: Boolean) -> Unit,
    onMessageShown: (AppMessage) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hostState = remember { SnackbarHostState() }
    AppMessageSnackbar(hostState = hostState, message = message, onMessageShown = onMessageShown)
    ActionFailedSnackbar(
        hostState = hostState,
        failedMessage =
            when ((actionState as? ActionState.Failed)?.action) {
                null -> null
                ContactAction.Refresh -> stringResource(Res.string.contacts_error_refresh)
                is ContactAction.Accept -> stringResource(Res.string.contacts_error_accept)
                is ContactAction.Reject -> stringResource(Res.string.contacts_error_reject)
            },
        actionState = actionState,
        onErrorHandled = onErrorHandled,
    )
    Scaffold(
        modifier = modifier.fillMaxSize().exposeTestTags(),
        topBar = {
            VivHomeTopBar(
                title = stringResource(Res.string.app_name),
                userName = currentUser?.displayName ?: "",
                userKey = currentUser?.username ?: "",
                userImageUrl = currentUser?.imageUrl,
                onAvatarClick = onOpenProfile,
                avatarContentDescription = stringResource(Res.string.contacts_open_profile),
                avatarButtonModifier = Modifier.testTag("action_profile"),
            )
        },
        floatingActionButton = {
            VivAddContactEntry(
                text = stringResource(Res.string.contacts_add_contact),
                onClick = onAddContact,
                modifier = Modifier.testTag("add_contact_button"),
            )
        },
        snackbarHost = { SnackbarHost(hostState) { Snackbar(it, Modifier.testTag("contacts_snackbar")) } },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            VivSearchField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = stringResource(Res.string.contacts_search_placeholder),
                clearContentDescription = stringResource(Res.string.contacts_search_clear),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).testTag("search"),
            )
            when (listState) {
                ContactListState.Loading ->
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.testTag("contacts_loading"))
                    }
                is ContactListState.Error ->
                    VivEmptyState(
                        icon = VivIcons.PersonAdd,
                        title = stringResource(Res.string.contacts_error_title),
                        message = stringResource(Res.string.contacts_error_message),
                        modifier = Modifier.testTag("contacts_error"),
                    )
                is ContactListState.Loaded -> {
                    val sections = contactSections(listState.friends, query)
                    if (!sections.hasAnyFriend) {
                        VivEmptyState(
                            icon = VivIcons.PersonAdd,
                            title = stringResource(Res.string.contacts_empty_title),
                            message = stringResource(Res.string.contacts_empty_message),
                            modifier = Modifier.testTag("contacts_empty"),
                            actionText = stringResource(Res.string.contacts_empty_action),
                            onAction = onAddContact,
                            actionButtonModifier = Modifier.testTag("empty_add_contact_button"),
                        )
                    } else {
                        ContactList(sections, query, onAccept, onReject, onCall)
                    }
                }
            }
        }
    }
}

/** Shows [message] in a short snackbar on [hostState] (queued behind any other snackbar). */
@Composable
private fun AppMessageSnackbar(
    hostState: SnackbarHostState,
    message: AppMessage?,
    onMessageShown: (AppMessage) -> Unit,
) {
    val text =
        when (message) {
            null -> null
            is AppMessage.WelcomeBack -> stringResource(Res.string.contacts_welcome_back, message.username)
            AppMessage.GoogleLinked -> stringResource(Res.string.social_linked)
            AppMessage.GoogleNotLinked -> stringResource(Res.string.social_not_linked)
            AppMessage.CallsUnavailable -> stringResource(Res.string.contacts_calls_unavailable)
        }
    val currentOnMessageShown by rememberUpdatedState(onMessageShown)
    LaunchedEffect(message) {
        if (message != null && text != null) {
            try {
                hostState.showSnackbar(message = text, duration = SnackbarDuration.Short)
            } finally {
                // Also when the screen leaves composition mid-snackbar, so it is not shown again.
                currentOnMessageShown(message)
            }
        }
    }
}

@Composable
private fun ContactList(
    sections: ContactSections,
    query: String,
    onAccept: (Friend) -> Unit,
    onReject: (Friend) -> Unit,
    onCall: (Friend) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("contacts_list"),
        // Room at the bottom so the FAB does not cover the last row.
        contentPadding = PaddingValues(bottom = 88.dp),
    ) {
        if (sections.requests.isNotEmpty()) {
            item(key = "requests_header") { RequestsHeader(sections.requests.size) }
            items(sections.requests, key = { "request_${it.friendId}" }) { friend ->
                VivRequestCard(
                    name = friend.name,
                    username = friend.username,
                    acceptText = stringResource(Res.string.contacts_accept),
                    onAccept = { onAccept(friend) },
                    onReject = { onReject(friend) },
                    rejectContentDescription = stringResource(Res.string.contacts_reject_description, friend.name),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    acceptButtonModifier = Modifier.testTag("accept_friendship_button"),
                    rejectButtonModifier = Modifier.testTag("reject_friendship_button"),
                    imageUrl = friend.image,
                )
            }
        }
        items(sections.contacts, key = { "contact_${it.friend.friendId}" }) { item ->
            VivContactRow(
                name = item.friend.name,
                username = item.friend.username,
                onCallClick = { onCall(item.friend) },
                callContentDescription = stringResource(Res.string.contacts_call_description, item.friend.name),
                modifier = Modifier.testTag("contact_row_${item.friend.username}"),
                pending = item.waitingForReply,
                pendingText = stringResource(Res.string.contacts_waiting_for_reply),
                callButtonModifier = Modifier.testTag("call_friend_button"),
                imageUrl = item.friend.image,
            )
        }
        // The search filters only the contacts, so the requests stay above this text.
        if (sections.contacts.isEmpty() && query.isNotBlank()) {
            item(key = "no_matches") {
                Text(
                    text = stringResource(Res.string.contacts_no_matches, query.trim()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(24.dp).testTag("contacts_no_matches"),
                )
            }
        }
    }
}

@Composable
private fun RequestsHeader(count: Int) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp)
                .testTag("requests_section"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.contacts_requests_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        VivBadge(count = count, modifier = Modifier.testTag("requests_badge"))
    }
}

@Preview
@Composable
private fun ContactsScreenPreviewLight() {
    VivTheme(darkTheme = false) { ContactsScreenPreviewContent() }
}

@Preview
@Composable
private fun ContactsScreenPreviewDark() {
    VivTheme(darkTheme = true) { ContactsScreenPreviewContent() }
}

@Composable
private fun ContactsScreenPreviewContent() {
    ContactsScreen(
        listState =
            ContactListState.Loaded(
                listOf(
                    Friend(11, "marta", "Marta", "", "marta@example.com", "PENDING"),
                    Friend(10, "jordi", "Jordi", "", "jordi@example.com", "ACCEPTED"),
                    Friend(12, "jordina", "Jordina", "", "jordina@example.com", "REQUESTED"),
                ),
            ),
        query = "",
        currentUser = CurrentUser(displayName = "Anna Puig", username = "anna"),
        actionState = ActionState.Idle,
        message = null,
        onQueryChange = {},
        onAccept = {},
        onReject = {},
        onCall = {},
        onAddContact = {},
        onOpenProfile = {},
        onErrorHandled = {},
        onMessageShown = {},
    )
}
