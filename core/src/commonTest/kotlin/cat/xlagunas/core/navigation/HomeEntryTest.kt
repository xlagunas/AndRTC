package cat.xlagunas.core.navigation

import assertk.assertThat
import assertk.assertions.containsExactly
import cat.xlagunas.test.utils.FakeNotificationAccess
import cat.xlagunas.test.utils.InMemoryKeyValueStore
import cat.xlagunas.test.utils.NavigationCall
import cat.xlagunas.test.utils.RecordingNavigator
import kotlin.test.Test

class HomeEntryTest {
    private val navigator = RecordingNavigator()
    private val access = FakeNotificationAccess()
    private val settings = InMemoryKeyValueStore()

    // A new instance each time: what was answered must come from the settings, not from memory.
    private fun homeEntry() = HomeEntry(navigator, access, settings)

    @Test
    fun givenPermissionNotNeeded_whenOpened_thenContacts() {
        homeEntry().open()

        assertThat(navigator.calls.values).containsExactly(NavigationCall.ToContacts)
    }

    @Test
    fun givenPermissionNeeded_whenOpened_thenNotifications() {
        access.permissionNeeded = true

        homeEntry().open()

        assertThat(navigator.calls.values).containsExactly(NavigationCall.ToNotifications)
    }

    @Test
    fun givenPageAnswered_whenOpenedAgain_thenContacts() {
        access.permissionNeeded = true

        homeEntry().onNotificationsAnswered()
        homeEntry().open()

        assertThat(navigator.calls.values).containsExactly(NavigationCall.ToContacts, NavigationCall.ToContacts)
    }

    @Test
    fun givenPageShownButNotAnswered_whenOpenedAgain_thenNotifications() {
        access.permissionNeeded = true

        homeEntry().open()
        homeEntry().open()

        assertThat(navigator.calls.values).containsExactly(NavigationCall.ToNotifications, NavigationCall.ToNotifications)
    }
}
