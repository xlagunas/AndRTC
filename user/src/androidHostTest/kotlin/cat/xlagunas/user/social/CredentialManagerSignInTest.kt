package cat.xlagunas.user.social

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.NoCredentialException
import assertk.assertThat
import assertk.assertions.isEqualTo
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CredentialManagerSignInTest {
    @Test
    fun givenCancellation_whenMapped_thenCancelled() {
        assertThat(signInFailure(GetCredentialCancellationException())).isEqualTo(SocialSignInFailure.Cancelled)
    }

    @Test
    fun givenNoCredential_whenMapped_thenNoAccount() {
        assertThat(signInFailure(NoCredentialException())).isEqualTo(SocialSignInFailure.NoAccount)
    }

    @Test
    fun givenOtherErrors_whenMapped_thenUnavailable() {
        assertThat(signInFailure(GetCredentialProviderConfigurationException())).isEqualTo(SocialSignInFailure.Unavailable)
        assertThat(signInFailure(GetCredentialUnknownException())).isEqualTo(SocialSignInFailure.Unavailable)
    }
}
