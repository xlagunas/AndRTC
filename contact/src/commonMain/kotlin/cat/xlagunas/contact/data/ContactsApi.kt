package cat.xlagunas.contact.data

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.http.appendPathSegments

class ContactsApi(private val client: HttpClient) {
    suspend fun searchContact(query: String): List<FriendDto> =
        client.get {
            url { appendPathSegments(listOf("contact", "search", query), encodeSlash = true) }
        }.body()

    suspend fun addContact(contactId: Long) {
        client.put("/contact/$contactId")
    }

    suspend fun acceptContact(contactId: Long) {
        client.post("/contact/$contactId/accept")
    }

    suspend fun rejectContact(contactId: Long) {
        client.post("/contact/$contactId/reject")
    }

    suspend fun listContacts(): List<FriendDto> = client.get("/contact/list").body()
}
