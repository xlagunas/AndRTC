package cat.xlagunas.user.auth

import androidx.annotation.StringRes
import cat.xlagunas.user.R

@StringRes
fun AuthError.messageRes(): Int =
    when (this) {
        AuthError.InvalidCredentials -> R.string.login_error_authentication
        AuthError.UserAlreadyExists -> R.string.error_user_already_registered
        AuthError.Rejected -> R.string.error_request_rejected
        AuthError.Server -> R.string.error_server
        AuthError.NoConnection -> R.string.error_no_connection
        AuthError.Unknown -> R.string.error_unknown
    }

/** Registration sends no credentials that could be wrong, so a 401 or 403 is a rejected request. */
@StringRes
fun AuthError.registrationMessageRes(): Int = if (this == AuthError.InvalidCredentials) AuthError.Rejected.messageRes() else messageRes()
