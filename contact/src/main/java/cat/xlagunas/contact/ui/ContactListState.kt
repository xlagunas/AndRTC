package cat.xlagunas.contact.ui

import cat.xlagunas.contact.domain.Friend

sealed interface ContactListState {
    data object Loading : ContactListState

    data class Loaded(val friends: List<Friend>) : ContactListState

    data class Error(val cause: Throwable) : ContactListState
}
