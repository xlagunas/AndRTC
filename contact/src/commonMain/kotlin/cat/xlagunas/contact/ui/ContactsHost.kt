package cat.xlagunas.contact.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cat.xlagunas.contact.ui.add.AddContactSheet
import cat.xlagunas.contact.ui.add.AddContactViewModel
import cat.xlagunas.contact.ui.home.ContactsScreen

/** Connects the contacts home and its Add contact sheet to their ViewModels. Effects are handled in composition. */
@Composable
fun ContactsHost(
    contactViewModel: ContactViewModel,
    addContactViewModel: AddContactViewModel,
) {
    val listState by contactViewModel.contactList.collectAsStateWithLifecycle()
    val query by contactViewModel.query.collectAsStateWithLifecycle()
    val currentUser by contactViewModel.currentUser.collectAsStateWithLifecycle()
    val actionState by contactViewModel.actionState.collectAsStateWithLifecycle()
    val message by contactViewModel.message.collectAsStateWithLifecycle()
    var showAddContact by rememberSaveable { mutableStateOf(false) }

    ContactsScreen(
        listState = listState,
        query = query,
        currentUser = currentUser,
        actionState = actionState,
        message = message,
        onQueryChange = contactViewModel::onQueryChange,
        onAccept = contactViewModel::acceptContactRequest,
        onReject = contactViewModel::rejectContactRequest,
        onCall = { contactViewModel.createCall(listOf(it)) },
        onAddContact = { showAddContact = true },
        onOpenProfile = contactViewModel::openProfile,
        onErrorHandled = contactViewModel::onErrorHandled,
        onMessageShown = contactViewModel::onMessageShown,
    )

    if (showAddContact) {
        val addQuery by addContactViewModel.query.collectAsStateWithLifecycle()
        val searchState by addContactViewModel.searchState.collectAsStateWithLifecycle()
        val addActionState by addContactViewModel.actionState.collectAsStateWithLifecycle()
        AddContactSheet(
            query = addQuery,
            searchState = searchState,
            actionState = addActionState,
            onQueryChange = addContactViewModel::onQueryChange,
            onSearch = addContactViewModel::search,
            onAdd = addContactViewModel::addContact,
            onErrorHandled = addContactViewModel::onErrorHandled,
            onDismiss = {
                addContactViewModel.onSheetDismissed()
                showAddContact = false
            },
        )
    }
}
