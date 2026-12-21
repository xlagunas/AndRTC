package cat.xlagunas.user.login

import cat.xlagunas.user.auth.AuthError

sealed class LoginState {
    object Idle : LoginState()

    object Loading : LoginState()
}

object SuccessLoginState : LoginState()

data class InvalidLoginState(val error: AuthError) : LoginState()
