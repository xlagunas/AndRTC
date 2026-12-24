package cat.xlagunas.user.notifications

import androidx.lifecycle.ViewModel
import cat.xlagunas.core.navigation.HomeEntry
import dev.zacsweers.metro.Inject

@Inject
class NotificationsViewModel(
    private val homeEntry: HomeEntry,
) : ViewModel() {
    private var answered = false

    /** Granted, denied or "Not now": continues to contacts, once. */
    fun onAnswered() {
        if (answered) return
        answered = true
        homeEntry.onNotificationsAnswered()
    }
}
