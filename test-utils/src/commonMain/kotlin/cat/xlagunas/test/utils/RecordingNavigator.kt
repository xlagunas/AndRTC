package cat.xlagunas.test.utils

import cat.xlagunas.core.navigation.Navigator

sealed interface NavigationCall {
    data class StartCall(
        val contactId: Long,
        val contactName: String,
        val contactUsername: String,
        val contactImageUrl: String?,
    ) : NavigationCall

    data object ToContacts : NavigationCall

    data object ToNotifications : NavigationCall

    data object ToProfile : NavigationCall

    data object ToLogin : NavigationCall

    data object ToRegistration : NavigationCall

    data object ToSocialRegistration : NavigationCall
}

/**
 * Navigator fake that records every navigation request in order.
 */
class RecordingNavigator : Navigator {
    val calls = StateRecorder<NavigationCall>()

    override fun startCall(
        contactId: Long,
        contactName: String,
        contactUsername: String,
        contactImageUrl: String?,
    ) = calls.record(NavigationCall.StartCall(contactId, contactName, contactUsername, contactImageUrl))

    override fun navigateToContacts() = calls.record(NavigationCall.ToContacts)

    override fun navigateToNotifications() = calls.record(NavigationCall.ToNotifications)

    override fun navigateToProfile() = calls.record(NavigationCall.ToProfile)

    override fun navigateToLogin() = calls.record(NavigationCall.ToLogin)

    override fun navigateToRegistration() = calls.record(NavigationCall.ToRegistration)

    override fun navigateToSocialRegistration() = calls.record(NavigationCall.ToSocialRegistration)
}
