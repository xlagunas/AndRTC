package cat.xlagunas.user.social

import cat.xlagunas.resources.Res
import cat.xlagunas.resources.error_unknown
import cat.xlagunas.resources.social_already_linked
import cat.xlagunas.resources.social_email_not_verified
import cat.xlagunas.resources.social_identity_in_use
import cat.xlagunas.resources.social_link_unavailable
import cat.xlagunas.resources.social_no_account
import cat.xlagunas.resources.social_unavailable
import org.jetbrains.compose.resources.StringResource

/** For the screens: ViewModels expose the [SocialLoginFailure] itself. */
fun SocialLoginFailure.message(): StringResource =
    when (this) {
        is SocialLoginFailure.SignIn ->
            if (failure == SocialSignInFailure.NoAccount) Res.string.social_no_account else Res.string.social_unavailable

        is SocialLoginFailure.Server ->
            when (error) {
                SocialError.UnsupportedProvider, SocialError.ProviderUnavailable -> Res.string.social_unavailable
                SocialError.EmailNotVerified -> Res.string.social_email_not_verified
                SocialError.AlreadyLinked -> Res.string.social_already_linked
                SocialError.IdentityInUse -> Res.string.social_identity_in_use
                else -> Res.string.error_unknown
            }
    }

/** [message] for a user who is already logged in: it must not suggest logging in with a password. */
fun SocialLoginFailure.linkMessage(): StringResource =
    message().let { if (it == Res.string.social_unavailable) Res.string.social_link_unavailable else it }
