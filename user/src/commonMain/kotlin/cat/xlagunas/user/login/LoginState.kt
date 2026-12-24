package cat.xlagunas.user.login

import cat.xlagunas.user.auth.AuthError

sealed class LoginState {
    object Idle : LoginState()

    object Loading : LoginState()

    /**
     * Logged in, but the Google token to link expired: the screen has to ask Google with [nonce]. Not a
     * data class: the nonce must not be printed.
     */
    class RequestingCredential(val nonce: String) : LoginState()
}

object SuccessLoginState : LoginState()

data class InvalidLoginState(val error: AuthError) : LoginState()
