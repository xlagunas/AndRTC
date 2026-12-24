package cat.xlagunas.user.auth

import io.ktor.client.plugins.ResponseException

/** Why a login or registration failed. The technical cause is only logged, never shown. */
enum class AuthError {
    InvalidCredentials,
    AlreadyRegistered,
    Unknown,
}

fun Throwable.toAuthError(): AuthError =
    when ((this as? ResponseException)?.response?.status?.value) {
        401, 403 -> AuthError.InvalidCredentials
        409 -> AuthError.AlreadyRegistered
        else -> AuthError.Unknown
    }
