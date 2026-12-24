package cat.xlagunas.call

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

class CallApi(private val client: HttpClient) {
    suspend fun createCall(callParticipants: CallParticipantsDto): CallDto =
        client.put("/call/") {
            contentType(ContentType.Application.Json)
            setBody(callParticipants)
        }.body()

    suspend fun getIceServers(): IceServersDto = client.get("/call/ice-servers").body()
}
