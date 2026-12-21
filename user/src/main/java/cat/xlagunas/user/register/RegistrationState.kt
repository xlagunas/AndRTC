package cat.xlagunas.user.register

import cat.xlagunas.user.auth.AuthError

sealed class RegistrationState {
    object Idle : RegistrationState()

    object Loading : RegistrationState()
}

object Success : RegistrationState()

data class RegistrationError(val error: AuthError) : RegistrationState()
