package cat.xlagunas.user.auth

import assertk.assertThat
import assertk.assertions.isEqualTo
import cat.xlagunas.user.R
import kotlinx.io.IOException
import org.junit.Test

class AuthErrorTest {
    // Stands for the timeout exceptions of the HTTP client, which are all IOException subclasses.
    private class TimeoutException : IOException("Request timeout has expired")

    @Test
    fun givenTimeout_whenMapped_thenNoConnection() {
        assertThat(TimeoutException().toAuthError()).isEqualTo(AuthError.NoConnection)
    }

    @Test
    fun givenUnexpectedFailure_whenMapped_thenUnknown() {
        assertThat(IllegalStateException().toAuthError()).isEqualTo(AuthError.Unknown)
    }

    @Test
    fun givenEachError_whenMessageRequested_thenItsStringResource() {
        assertThat(AuthError.InvalidCredentials.messageRes()).isEqualTo(R.string.login_error_authentication)
        assertThat(AuthError.UserAlreadyExists.messageRes()).isEqualTo(R.string.error_user_already_registered)
        assertThat(AuthError.Rejected.messageRes()).isEqualTo(R.string.error_request_rejected)
        assertThat(AuthError.Server.messageRes()).isEqualTo(R.string.error_server)
        assertThat(AuthError.NoConnection.messageRes()).isEqualTo(R.string.error_no_connection)
        assertThat(AuthError.Unknown.messageRes()).isEqualTo(R.string.error_unknown)
    }

    @Test
    fun givenInvalidCredentialsOnRegister_whenMessageRequested_thenRequestRejected() {
        assertThat(AuthError.InvalidCredentials.registrationMessageRes()).isEqualTo(R.string.error_request_rejected)
        assertThat(AuthError.UserAlreadyExists.registrationMessageRes()).isEqualTo(R.string.error_user_already_registered)
    }
}
