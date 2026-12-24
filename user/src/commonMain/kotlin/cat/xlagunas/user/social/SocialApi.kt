package cat.xlagunas.user.social

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

private const val PROVIDER_GOOGLE = "google"

class SocialApi(private val client: HttpClient) {
    internal suspend fun requestNonce(): NonceDto = client.post("/auth/social/nonce").body()

    internal suspend fun login(idToken: String): SocialResponseDto =
        client.post("/auth/social") {
            contentType(ContentType.Application.Json)
            setBody(SocialTokenDto(PROVIDER_GOOGLE, idToken))
        }.body()

    internal suspend fun register(
        idToken: String,
        username: String,
        firstName: String,
        lastName: String,
    ): SocialResponseDto =
        client.post("/auth/social/register") {
            contentType(ContentType.Application.Json)
            setBody(SocialRegistrationDto(PROVIDER_GOOGLE, idToken, username, firstName, lastName))
        }.body()

    internal suspend fun link(idToken: String) {
        client.post("/user/identities") {
            contentType(ContentType.Application.Json)
            setBody(SocialTokenDto(PROVIDER_GOOGLE, idToken))
        }
    }
}
