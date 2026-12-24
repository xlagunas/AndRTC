package cat.xlagunas.user.notifications

import androidx.lifecycle.ViewModel
import cat.xlagunas.core.navigation.HomeEntry
import dev.zacsweers.metro.Inject

@Inject
class NotificationsViewModel(
    private val homeEntry: HomeEntry,
) : ViewModel() {
    // Kept here because the system request outlives a rotation of the screen.
    private var requestInFlight = false
    private var answered = false

    /** True when the screen must make the system request; false while one is already open. */
    fun startRequest(): Boolean {
        if (requestInFlight || answered) return false
        requestInFlight = true
        return true
    }

    /** The system request closed, whatever the result. */
    fun onRequestFinished() {
        requestInFlight = false
    }

    /**
     * Granted, denied or "Not now": continues to contacts, once. Ignored while the system request
     * is open, because its own answer is still to come.
     */
    fun onAnswered() {
        if (requestInFlight || answered) return
        answered = true
        homeEntry.onNotificationsAnswered()
    }
}
