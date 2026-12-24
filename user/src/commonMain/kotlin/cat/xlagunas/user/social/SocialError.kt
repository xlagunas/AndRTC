package cat.xlagunas.user.social

/** Why a Google request failed, from the `code` of the backend's error body. */
enum class SocialError {
    InvalidRequest,
    UnsupportedProvider,
    InvalidToken,
    EmailNotVerified,
    UsernameTaken,
    EmailInUse,
    IdentityInUse,
    AlreadyLinked,
    ProviderUnavailable,
    Unknown,
}

/**
 * A refused or failed Google request. [suggestion] comes with [SocialError.UsernameTaken]. It has no
 * cause on purpose: the underlying exception can quote a response body.
 */
class SocialException(
    val error: SocialError,
    val suggestion: SocialSuggestion?,
) : Exception(error.name)

internal fun socialErrorOf(code: String): SocialError =
    when (code) {
        "INVALID_REQUEST" -> SocialError.InvalidRequest
        "UNSUPPORTED_PROVIDER" -> SocialError.UnsupportedProvider
        "INVALID_TOKEN" -> SocialError.InvalidToken
        "EMAIL_NOT_VERIFIED" -> SocialError.EmailNotVerified
        "USERNAME_TAKEN" -> SocialError.UsernameTaken
        "EMAIL_IN_USE" -> SocialError.EmailInUse
        "IDENTITY_IN_USE" -> SocialError.IdentityInUse
        "ALREADY_LINKED" -> SocialError.AlreadyLinked
        "PROVIDER_UNAVAILABLE" -> SocialError.ProviderUnavailable
        else -> SocialError.Unknown
    }
