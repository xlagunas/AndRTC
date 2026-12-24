package cat.xlagunas.core.navigation

/** How other modules open the conference screen without referencing it. */
object ConferenceEntry {
    /**
     * The in-app entry: a non-exported `activity-alias` of the conference activity. Only this app can
     * start it, so the conference honours the contact extras (and joins without asking) only through it;
     * the exported activity serves external room links, which ask before joining.
     */
    const val IN_APP_ENTRY_CLASS = "cat.xlagunas.conference.ui.InAppConferenceEntry"
    const val EXTRA_CONTACT_ID = "contact_id"
    const val EXTRA_CONTACT_NAME = "contact_name"
    const val EXTRA_CONTACT_USERNAME = "contact_username"
    const val EXTRA_CONTACT_IMAGE = "contact_image"
}
