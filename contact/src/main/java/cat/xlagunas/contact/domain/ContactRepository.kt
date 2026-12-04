package cat.xlagunas.contact.domain

import kotlinx.coroutines.flow.Flow

interface ContactRepository {
    suspend fun searchContact(query: String): List<Friend>

    suspend fun requestFriendship(friend: Friend)

    fun getContacts(): Flow<List<Friend>>

    suspend fun forceUpdate()

    suspend fun addContact(friend: Friend)

    suspend fun rejectContact(friend: Friend)
}
