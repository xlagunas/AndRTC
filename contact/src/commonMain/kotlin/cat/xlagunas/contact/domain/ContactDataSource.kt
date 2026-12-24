package cat.xlagunas.contact.domain

import kotlinx.coroutines.flow.Flow

interface ContactDataSource {
    suspend fun searchContacts(searchTerm: String): List<Friend>

    suspend fun requestFriendship(friend: Friend)

    fun getContacts(): Flow<List<Friend>>

    suspend fun acceptContact(friend: Friend)

    suspend fun rejectContact(friend: Friend)
}
