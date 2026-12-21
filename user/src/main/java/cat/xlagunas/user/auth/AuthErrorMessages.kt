package cat.xlagunas.user.auth

import androidx.annotation.StringRes
import cat.xlagunas.user.R

/** For the screens: ViewModels expose the [AuthError] itself. */
@StringRes
fun AuthError.messageRes(): Int =
    when (this) {
        AuthError.InvalidCredentials -> R.string.error_authentication
        AuthError.AlreadyRegistered -> R.string.error_user_already_registered
        AuthError.Unknown -> R.string.error_unknown
    }
