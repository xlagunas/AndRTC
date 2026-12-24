package cat.xlagunas.user.social

/** What Google knows about a new user, to prefill the registration. */
class SocialSuggestion(
    val username: String,
    val firstName: String,
    val lastName: String,
    val email: String,
    val imageUrl: String?,
)

sealed interface SocialLoginResult {
    data object Authenticated : SocialLoginResult

    class RegistrationRequired(val suggestion: SocialSuggestion) : SocialLoginResult
}

/** Google login against the Viv backend. Every failure is a [SocialException]. */
interface SocialRepository {
    suspend fun requestNonce(): String

    /** On [SocialLoginResult.Authenticated] the session is already saved. */
    suspend fun login(idToken: String): SocialLoginResult

    /** Creates the account and saves its session. */
    suspend fun register(
        idToken: String,
        username: String,
        firstName: String,
        lastName: String,
    )

    /** Links Google to the logged in user and refreshes the stored user. */
    suspend fun link(idToken: String)
}
