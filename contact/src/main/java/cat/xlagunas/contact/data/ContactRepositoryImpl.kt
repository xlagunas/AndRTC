package cat.xlagunas.contact.data

import cat.xlagunas.contact.domain.ContactCache
import cat.xlagunas.contact.domain.ContactRepository
import cat.xlagunas.contact.domain.Friend
import cat.xlagunas.core.scheduler.CoroutineDispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import javax.inject.Inject

class ContactRepositoryImpl
    @Inject
    constructor(
        private val localContactDataSource: LocalContactDataSource,
        private val remoteContactDataSource: RemoteContactDataSource,
        private val cache: ContactCache,
        private val dispatchers: CoroutineDispatchers,
    ) : ContactRepository {
        override suspend fun requestFriendship(friend: Friend) {
            withContext(dispatchers.io) {
                remoteContactDataSource.requestFriendship(friend)
                localContactDataSource.requestFriendship(friend)
            }
        }

        override suspend fun searchContact(query: String): List<Friend> =
            withContext(dispatchers.io) { remoteContactDataSource.searchContacts(query) }

        override fun observeContacts(): Flow<List<Friend>> = localContactDataSource.getContacts().flowOn(dispatchers.io)

        override suspend fun refreshContactsIfStale() {
            withContext(dispatchers.io) {
                if (!cache.isCacheValid()) updateContacts(remoteContactDataSource.fetchContacts())
            }
        }

        override suspend fun forceUpdate() {
            withContext(dispatchers.io) {
                cache.invalidateCache()
                updateContacts(remoteContactDataSource.fetchContacts())
            }
        }

        override suspend fun addContact(friend: Friend) {
            withContext(dispatchers.io) {
                remoteContactDataSource.acceptContact(friend)
                localContactDataSource.acceptContact(friend)
            }
        }

        override suspend fun rejectContact(friend: Friend) {
            withContext(dispatchers.io) {
                remoteContactDataSource.rejectContact(friend)
                localContactDataSource.rejectContact(friend)
            }
        }

        private suspend fun updateContacts(friends: List<Friend>) {
            localContactDataSource.updateContacts(friends)
            cache.updateCache()
        }
    }
