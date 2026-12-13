package cat.xlagunas.user.auth

import io.ktor.client.plugins.ResponseException
import kotlinx.io.IOException

/** Why a login or registration failed. The technical cause is only logged, never shown. */
sealed interface AuthError {
    /** 401 or 403. */
    data object InvalidCredentials : AuthError

    /** 409. */
    data object UserAlreadyExists : AuthError

    /** Any other 4xx. */
    data object Rejected : AuthError

    /** 5xx. */
    data object Server : AuthError

    /** The request got no response: dropped connection or timeout. */
    data object NoConnection : AuthError

    /** Everything else, including a malformed body. */
    data object Unknown : AuthError
}

fun Throwable.toAuthError(): AuthError =
    when (this) {
        is ResponseException ->
            when (response.status.value) {
                401, 403 -> AuthError.InvalidCredentials
                409 -> AuthError.UserAlreadyExists
                in 400..499 -> AuthError.Rejected
                in 500..599 -> AuthError.Server
                else -> AuthError.Unknown
            }
        is IOException -> AuthError.NoConnection
        else -> AuthError.Unknown
    }
