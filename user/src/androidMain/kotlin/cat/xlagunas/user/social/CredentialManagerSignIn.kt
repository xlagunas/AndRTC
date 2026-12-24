package cat.xlagunas.user.social

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import co.touchlab.kermit.Logger
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException

private val log = Logger.withTag("CredentialManagerSignIn")

/** Google sign-in with Credential Manager. [serverClientId] is the web client ID of the backend. */
class CredentialManagerSignInFactory(
    private val serverClientId: String,
) : SocialSignInFactory {
    override fun create(activity: Activity): SocialSignIn = CredentialManagerSignIn(activity, serverClientId)
}

private class CredentialManagerSignIn(
    private val activity: Activity,
    private val serverClientId: String,
) : SocialSignIn {
    override suspend fun signIn(nonce: String): SocialCredential {
        val option = GetSignInWithGoogleOption.Builder(serverClientId).setNonce(nonce).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential =
            try {
                CredentialManager.create(activity).getCredential(activity, request).credential
            } catch (e: GetCredentialException) {
                // Only the type: the message of the provider is not ours to log.
                log.i("No Google credential (${e::class.simpleName})")
                throw SocialSignInException(signInFailure(e), e)
            }
        if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            throw SocialSignInException(SocialSignInFailure.Unavailable)
        }
        return try {
            SocialCredential(GoogleIdTokenCredential.createFrom(credential.data).idToken)
        } catch (e: GoogleIdTokenParsingException) {
            throw SocialSignInException(SocialSignInFailure.Unavailable, e)
        }
    }
}

internal fun signInFailure(e: GetCredentialException): SocialSignInFailure =
    when (e) {
        is GetCredentialCancellationException -> SocialSignInFailure.Cancelled
        is NoCredentialException -> SocialSignInFailure.NoAccount
        else -> SocialSignInFailure.Unavailable
    }
