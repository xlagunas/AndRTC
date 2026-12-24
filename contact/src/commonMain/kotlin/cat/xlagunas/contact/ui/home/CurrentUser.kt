package cat.xlagunas.contact.ui.home

/** The logged-in user as the contacts home shows it: the avatar initials and colour in the top bar. */
data class CurrentUser(val displayName: String, val username: String, val imageUrl: String? = null)
