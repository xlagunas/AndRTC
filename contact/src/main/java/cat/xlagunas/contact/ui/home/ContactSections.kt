package cat.xlagunas.contact.ui.home

import cat.xlagunas.contact.data.Relationship
import cat.xlagunas.contact.domain.Friend

/** A row of the contacts list: an accepted contact, or a sent request [waitingForReply]. */
data class ContactItem(val friend: Friend, val waitingForReply: Boolean)

/**
 * What the contacts home shows: incoming [requests], the [contacts] list (already filtered by the
 * search query) and whether the user has any friend at all, before filtering.
 */
data class ContactSections(val requests: List<Friend>, val contacts: List<ContactItem>, val hasAnyFriend: Boolean)

/**
 * Splits [friends] into incoming requests (PENDING, never filtered) and contacts (ACCEPTED, and
 * REQUESTED as waiting for reply), keeping the stored order. Contacts are filtered by [query],
 * trimmed, contained in the name or username ignoring case; a blank query does not filter. NONE
 * and unknown statuses are dropped.
 */
fun contactSections(
    friends: List<Friend>,
    query: String,
): ContactSections {
    val requests = friends.filter { it.relationshipStatus == Relationship.PENDING.name }
    val contacts =
        friends.mapNotNull { friend ->
            when (friend.relationshipStatus) {
                Relationship.ACCEPTED.name -> ContactItem(friend, waitingForReply = false)
                Relationship.REQUESTED.name -> ContactItem(friend, waitingForReply = true)
                else -> null
            }
        }
    val term = query.trim()
    val filtered =
        if (term.isEmpty()) {
            contacts
        } else {
            contacts.filter {
                it.friend.name.contains(term, ignoreCase = true) || it.friend.username.contains(term, ignoreCase = true)
            }
        }
    return ContactSections(requests, filtered, hasAnyFriend = requests.isNotEmpty() || contacts.isNotEmpty())
}
