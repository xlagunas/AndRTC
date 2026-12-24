package cat.xlagunas.contact.domain

import kotlinx.coroutines.flow.Flow

interface ContactRepository {
    suspend fun searchContact(query: String): List<Friend>

    suspend fun requestFriendship(friend: Friend)

    /** The stored contacts of the current user, without hitting the network. */
    fun observeContacts(): Flow<List<Friend>>

    /** When the cache is invalid, fetches the contacts, stores them and updates the cache. Throws on failure. */
    suspend fun refreshContactsIfStale()

    suspend fun forceUpdate()

    suspend fun addContact(friend: Friend)

    suspend fun rejectContact(friend: Friend)
}
