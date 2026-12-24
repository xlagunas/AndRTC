package cat.xlagunas.user.social

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager

/** So Credential Manager does not offer the account of the user who logged out. */
class CredentialManagerSignOut(
    private val context: Context,
) : SocialSignOut {
    override suspend fun signOut() {
        CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
    }
}
