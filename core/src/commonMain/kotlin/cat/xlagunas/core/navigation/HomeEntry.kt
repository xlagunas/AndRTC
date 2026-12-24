package cat.xlagunas.core.navigation

import cat.xlagunas.core.notification.NotificationAccess
import cat.xlagunas.core.persistence.KeyValueStore
import dev.zacsweers.metro.Inject

/**
 * Where a logged-in user lands: contacts, or first the page that asks for notifications. Logging
 * out clears the [settings], so the page can be shown again after the next login.
 */
@Inject
class HomeEntry(
    private val navigator: Navigator,
    private val access: NotificationAccess,
    private val settings: KeyValueStore,
) {
    /** Opens the notifications page if it is still due, otherwise contacts. */
    fun open() {
        if (access.needsPermission() && !settings.getBoolean(PAGE_ANSWERED, false)) {
            navigator.navigateToNotifications()
        } else {
            navigator.navigateToContacts()
        }
    }

    /** The person answered the page: it is not due again until the next login. Opens contacts. */
    fun onNotificationsAnswered() {
        settings.putBoolean(PAGE_ANSWERED, true)
        navigator.navigateToContacts()
    }

    private companion object {
        const val PAGE_ANSWERED = "notifications_page_answered"
    }
}
