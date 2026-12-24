package cat.xlagunas.user.social

import assertk.assertThat
import assertk.assertions.isEqualTo
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.error_unknown
import cat.xlagunas.resources.social_already_linked
import cat.xlagunas.resources.social_email_not_verified
import cat.xlagunas.resources.social_identity_in_use
import cat.xlagunas.resources.social_link_unavailable
import cat.xlagunas.resources.social_no_account
import cat.xlagunas.resources.social_unavailable
import kotlin.test.Test

class SocialErrorMessagesTest {
    @Test
    fun givenSignInFailure_whenMessage_thenItsOwnText() {
        assertThat(SocialLoginFailure.SignIn(SocialSignInFailure.NoAccount).message()).isEqualTo(Res.string.social_no_account)
        assertThat(SocialLoginFailure.SignIn(SocialSignInFailure.Unavailable).message()).isEqualTo(Res.string.social_unavailable)
    }

    @Test
    fun givenServerError_whenMessage_thenItsOwnText() {
        SocialError.entries.forEach { error ->
            val expected =
                when (error) {
                    SocialError.UnsupportedProvider, SocialError.ProviderUnavailable -> Res.string.social_unavailable
                    SocialError.EmailNotVerified -> Res.string.social_email_not_verified
                    SocialError.AlreadyLinked -> Res.string.social_already_linked
                    SocialError.IdentityInUse -> Res.string.social_identity_in_use
                    else -> Res.string.error_unknown
                }

            assertThat(SocialLoginFailure.Server(error).message()).isEqualTo(expected)
        }
    }

    @Test
    fun givenLoggedInUser_whenLinkMessage_thenOnlyUnavailableChanges() {
        val signIn = SocialSignInFailure.entries.map { SocialLoginFailure.SignIn(it) }
        val server = SocialError.entries.map { SocialLoginFailure.Server(it) }
        (signIn + server).forEach { failure ->
            val expected =
                if (failure.message() == Res.string.social_unavailable) Res.string.social_link_unavailable else failure.message()

            assertThat(failure.linkMessage()).isEqualTo(expected)
        }
    }
}
