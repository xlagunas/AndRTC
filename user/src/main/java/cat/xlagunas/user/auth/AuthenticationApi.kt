package cat.xlagunas.user.auth

import cat.xlagunas.user.UserDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

class AuthenticationApi(private val client: HttpClient) {
    suspend fun registerUser(userDto: UserDto) {
        client.put("/user/") {
            contentType(ContentType.Application.Json)
            setBody(userDto)
        }
    }

    suspend fun getUser(): UserDto = client.get("/user/").body()

    suspend fun loginUser(authCredentials: AuthDto): AuthTokenDto =
        client.post("/auth/") {
            contentType(ContentType.Application.Json)
            setBody(authCredentials)
        }.body()

    suspend fun refreshUserToken(): AuthTokenDto = client.get("/refresh/").body()
}
