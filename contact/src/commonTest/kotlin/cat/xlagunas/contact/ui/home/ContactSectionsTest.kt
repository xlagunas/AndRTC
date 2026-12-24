package cat.xlagunas.contact.ui.home

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import cat.xlagunas.contact.core.jordi
import cat.xlagunas.contact.core.marta
import cat.xlagunas.contact.domain.Friend
import kotlin.test.Test

class ContactSectionsTest {
    @Test
    fun givenPendingFriend_whenSections_thenInRequests() {
        val sections = contactSections(listOf(marta), query = "")

        assertThat(sections.requests).containsExactly(marta)
        assertThat(sections.contacts).isEmpty()
    }

    @Test
    fun givenAcceptedFriend_whenSections_thenContactNotWaiting() {
        val sections = contactSections(listOf(jordi), query = "")

        assertThat(sections.contacts).containsExactly(ContactItem(jordi, waitingForReply = false))
        assertThat(sections.requests).isEmpty()
    }

    @Test
    fun givenRequestedFriend_whenSections_thenContactWaitingForReply() {
        val sections = contactSections(listOf(jordina), query = "")

        assertThat(sections.contacts).containsExactly(ContactItem(jordina, waitingForReply = true))
    }

    @Test
    fun givenNoneFriend_whenSections_thenDropped() {
        val sections = contactSections(listOf(stranger, unknown), query = "")

        assertThat(sections.requests).isEmpty()
        assertThat(sections.contacts).isEmpty()
        assertThat(sections.hasAnyFriend).isFalse()
    }

    @Test
    fun givenBlankQuery_whenSections_thenNoFilter() {
        val sections = contactSections(listOf(jordi, pau, jordina), query = "   ")

        assertThat(sections.contacts.map { it.friend }).containsExactly(jordi, pau, jordina)
    }

    @Test
    fun givenQueryMatchingUsernameOnly_whenSections_thenContactKept() {
        val sections = contactSections(listOf(pau.copy(name = "Pau Vidal", username = "pvx"), jordi), query = "pvx")

        assertThat(sections.contacts.map { it.friend.username }).containsExactly("pvx")
    }

    @Test
    fun givenMixedCaseQueryWithSpaces_whenSections_thenMatchesTrimmedIgnoringCase() {
        val sections = contactSections(listOf(jordi, pau), query = "  JOR ")

        assertThat(sections.contacts.map { it.friend }).containsExactly(jordi)
    }

    @Test
    fun givenQuery_whenSections_thenRequestsNotFiltered() {
        val sections = contactSections(listOf(marta, jordi), query = "jor")

        assertThat(sections.requests).containsExactly(marta)
        assertThat(sections.contacts.map { it.friend }).containsExactly(jordi)
    }

    @Test
    fun givenNoFriends_whenSections_thenHasAnyFriendFalse() {
        val sections = contactSections(emptyList(), query = "")

        assertThat(sections.hasAnyFriend).isFalse()
    }

    @Test
    fun givenQueryWithoutMatches_whenSections_thenEmptyListsButHasAnyFriend() {
        val sections = contactSections(listOf(jordi, pau), query = "zzz")

        assertThat(sections.requests).isEmpty()
        assertThat(sections.contacts).isEmpty()
        assertThat(sections.hasAnyFriend).isTrue()
    }

    private companion object {
        val jordina = Friend(12, "jordina", "Jordina", "", "jordina@example.com", "REQUESTED")
        val pau = Friend(13, "pau", "Pau", "", "pau@example.com", "ACCEPTED")
        val stranger = Friend(14, "stranger", "Stranger", "", "stranger@example.com", "NONE")
        val unknown = Friend(15, "unknown", "Unknown", "", "unknown@example.com", "BLOCKED")
    }
}
