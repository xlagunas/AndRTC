package cat.xlagunas.contact.data

import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

interface ContactsApi {
    @GET("/contact/search/{filter}")
    suspend fun searchContact(
        @Path("filter") query: String,
    ): List<FriendDto>

    @PUT("/contact/{contactId}")
    suspend fun addContact(
        @Path("contactId") contactId: Long,
    )

    @POST("/contact/{contactId}/accept")
    suspend fun acceptContact(
        @Path("contactId") contactId: Long,
    )

    @POST("/contact/{contactId}/reject")
    suspend fun rejectContact(
        @Path("contactId") contactId: Long,
    )

    @GET("/contact/list")
    suspend fun listContacts(): List<FriendDto>
}
