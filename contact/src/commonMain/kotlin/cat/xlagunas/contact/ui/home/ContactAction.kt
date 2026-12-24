package cat.xlagunas.contact.ui.home

import cat.xlagunas.contact.domain.Friend

/** The actions of the contacts home screen that hit the network. */
sealed interface ContactAction {
    data object Refresh : ContactAction

    data class Accept(val friend: Friend) : ContactAction

    data class Reject(val friend: Friend) : ContactAction
}
