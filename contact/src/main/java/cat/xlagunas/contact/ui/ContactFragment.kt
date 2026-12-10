package cat.xlagunas.contact.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cat.xlagunas.contact.ui.add.AddContactSheet
import cat.xlagunas.contact.ui.add.AddContactViewModel
import cat.xlagunas.contact.ui.home.ContactsScreen
import cat.xlagunas.core.OpenForTesting
import cat.xlagunas.core.common.viewModel
import cat.xlagunas.designsystem.theme.VivTheme

/** Hosts the contacts home and its Add contact sheet. Effects (snackbars, retries) are handled in composition. */
@OpenForTesting
class ContactFragment : Fragment() {
    private lateinit var contactViewModel: ContactViewModel
    private lateinit var addContactViewModel: AddContactViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Created before the view so the first composition can read them.
        contactViewModel = viewModel(ContactViewModel::class.java)
        addContactViewModel = viewModel(AddContactViewModel::class.java)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View =
        ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                VivTheme {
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
            }
        }
}
