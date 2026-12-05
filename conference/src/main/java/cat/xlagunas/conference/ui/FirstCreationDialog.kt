package cat.xlagunas.conference.ui

import android.os.Bundle
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager

/**
 * Shows the dialog [create] builds only when its activity is created for the first time
 * ([savedInstanceState] is null). On a recreation the [FragmentManager] restores the dialog if it was
 * still open, and a dialog already dismissed must not come back.
 */
internal fun showOnFirstCreation(
    fragmentManager: FragmentManager,
    savedInstanceState: Bundle?,
    tag: String,
    create: () -> DialogFragment,
) {
    if (savedInstanceState == null) create().show(fragmentManager, tag)
}
