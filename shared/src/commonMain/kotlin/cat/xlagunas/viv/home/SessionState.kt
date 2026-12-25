package cat.xlagunas.viv.home

sealed interface SessionState {
    data object Unknown : SessionState

    data object LoggedIn : SessionState

    data object LoggedOut : SessionState
}
