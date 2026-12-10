package cat.xlagunas.contact.ui.add

import cat.xlagunas.contact.data.Relationship
import cat.xlagunas.contact.domain.Friend

/** The actions of the Add contact sheet that hit the network. */
sealed interface AddContactAction {
    data class Search(val query: String) : AddContactAction

    data class Add(val friend: Friend) : AddContactAction
}

enum class SearchResultStatus { Add, Sent, AlreadyContact }

data class SearchResult(val friend: Friend, val status: SearchResultStatus)

sealed interface AddContactSearchState {
    data object Idle : AddContactSearchState

    data object Loading : AddContactSearchState

    data class Results(val results: List<SearchResult>) : AddContactSearchState
}

/**
 * What a search result offers for the stored [relationshipStatus]. A user who already sent a
 * request (PENDING) or any unknown status counts as already a contact.
 */
fun searchResultStatus(relationshipStatus: String): SearchResultStatus =
    when (relationshipStatus) {
        Relationship.NONE.name -> SearchResultStatus.Add
        Relationship.REQUESTED.name -> SearchResultStatus.Sent
        else -> SearchResultStatus.AlreadyContact
    }
