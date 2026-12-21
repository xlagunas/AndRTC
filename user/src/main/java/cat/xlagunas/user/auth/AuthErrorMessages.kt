package cat.xlagunas.user.auth

import cat.xlagunas.resources.Res
import cat.xlagunas.resources.error_authentication
import cat.xlagunas.resources.error_unknown
import cat.xlagunas.resources.error_user_already_registered
import org.jetbrains.compose.resources.StringResource

/** For the screens: ViewModels expose the [AuthError] itself. */
fun AuthError.message(): StringResource =
    when (this) {
        AuthError.InvalidCredentials -> Res.string.error_authentication
        AuthError.AlreadyRegistered -> Res.string.error_user_already_registered
        AuthError.Unknown -> Res.string.error_unknown
    }
