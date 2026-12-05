package cat.xlagunas.conference.ui

import cat.xlagunas.conference.domain.MediaRequest

/** The media the user picked for the conference, until the screen handles it. */
sealed interface MediaRequestState {
    /** Nothing to handle: no media picked yet, or the pick was already handled. */
    data object None : MediaRequestState

    /** The user picked [request]; the screen checks its permissions and starts the conference. */
    data class Requested(val request: MediaRequest) : MediaRequestState
}
