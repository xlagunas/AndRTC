package cat.xlagunas.user.profile

import cat.xlagunas.user.User

sealed interface ProfileUserState {
    data object Loading : ProfileUserState

    data class Loaded(val user: User) : ProfileUserState
}
