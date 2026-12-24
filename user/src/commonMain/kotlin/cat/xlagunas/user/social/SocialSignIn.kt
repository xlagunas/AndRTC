package cat.xlagunas.user.social

/** What the platform's Google sign-in returns. Not a data class: the token must not be printed. */
class SocialCredential(val idToken: String)

enum class SocialSignInFailure {
    Cancelled,
    NoAccount,
    Unavailable,
}

class SocialSignInException(
    val failure: SocialSignInFailure,
    cause: Throwable? = null,
) : Exception(failure.name, cause)

/** Asks the platform for a Google ID token carrying [signIn]'s nonce. Fails with [SocialSignInException]. */
fun interface SocialSignIn {
    suspend fun signIn(nonce: String): SocialCredential
}
