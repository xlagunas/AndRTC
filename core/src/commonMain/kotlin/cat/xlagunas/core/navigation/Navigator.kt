package cat.xlagunas.core.navigation

interface Navigator {
    fun startCall(
        contactId: Long,
        contactName: String,
        contactUsername: String,
        contactImageUrl: String?,
    )

    fun navigateToContacts()

    fun navigateToProfile()

    fun navigateToLogin()

    fun navigateToRegistration()

    /** The "Choose your username" screen of a new Google user. */
    fun navigateToSocialRegistration()
}
