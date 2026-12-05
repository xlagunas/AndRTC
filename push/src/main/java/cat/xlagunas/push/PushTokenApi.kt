package cat.xlagunas.push

import io.ktor.client.HttpClient
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

class PushTokenApi(private val client: HttpClient) {
    suspend fun addPushToken(token: PushTokenDto) {
        client.put("/token/") {
            contentType(ContentType.Application.Json)
            setBody(token)
        }
    }
}
