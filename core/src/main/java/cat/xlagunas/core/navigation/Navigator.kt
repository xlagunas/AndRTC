package cat.xlagunas.core.navigation

interface Navigator {
    fun startCall(
        contactId: Long,
        contactName: String,
        contactUsername: String,
    )

    fun navigateToContacts()

    fun navigateToProfile()

    fun navigateToLogin()

    fun navigateToRegistration()
}
