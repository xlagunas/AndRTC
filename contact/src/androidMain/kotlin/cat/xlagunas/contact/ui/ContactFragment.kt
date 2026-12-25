package cat.xlagunas.contact.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import cat.xlagunas.contact.ui.add.AddContactViewModel
import cat.xlagunas.core.common.viewModel
import cat.xlagunas.designsystem.theme.VivTheme

/** Hosts the contacts home and its Add contact sheet, connected in [ContactsHost]. */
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
                    ContactsHost(contactViewModel, addContactViewModel)
                }
            }
        }
}
