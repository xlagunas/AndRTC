package cat.xlagunas.user.social

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// The DTOs that carry a token or a nonce leave it out of toString(), so it cannot reach a log.

@Serializable
internal class NonceDto(
    @SerialName("nonce") val nonce: String,
)

/** Body of the login and link requests. */
@Serializable
internal class SocialTokenDto(
    @SerialName("provider") val provider: String,
    @SerialName("idToken") val idToken: String,
)

@Serializable
internal class SocialRegistrationDto(
    @SerialName("provider") val provider: String,
    @SerialName("idToken") val idToken: String,
    @SerialName("username") val username: String,
    @SerialName("firstname") val firstName: String,
    @SerialName("lastname") val lastName: String,
)

@Serializable
internal class SocialResponseDto(
    @SerialName("status") val status: String,
    @SerialName("token") val token: String? = null,
    @SerialName("suggestion") val suggestion: SocialSuggestionDto? = null,
)

@Serializable
internal class SocialSuggestionDto(
    @SerialName("username") val username: String? = null,
    @SerialName("firstname") val firstName: String? = null,
    @SerialName("lastname") val lastName: String? = null,
    @SerialName("email") val email: String,
    @SerialName("profilePic") val profilePic: String? = null,
) {
    fun toSuggestion() =
        SocialSuggestion(
            username = username.orEmpty(),
            firstName = firstName.orEmpty(),
            lastName = lastName.orEmpty(),
            email = email,
            imageUrl = profilePic,
        )
}

@Serializable
internal class SocialErrorDto(
    @SerialName("code") val code: String,
    @SerialName("suggestion") val suggestion: SocialSuggestionDto? = null,
)
