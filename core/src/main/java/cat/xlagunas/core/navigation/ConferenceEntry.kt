package cat.xlagunas.core.navigation

/** How other modules open the conference screen, which lives in a dynamic feature they cannot reference. */
object ConferenceEntry {
    const val ACTIVITY_CLASS = "cat.xlagunas.conference.ui.ConferenceActivity"
    const val EXTRA_CONTACT_ID = "contact_id"
    const val EXTRA_CONTACT_NAME = "contact_name"
    const val EXTRA_CONTACT_USERNAME = "contact_username"
}
