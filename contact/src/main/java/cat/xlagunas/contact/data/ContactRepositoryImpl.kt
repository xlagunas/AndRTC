package cat.xlagunas.contact.data

import cat.xlagunas.contact.domain.ContactCache
import cat.xlagunas.contact.domain.ContactRepository
import cat.xlagunas.contact.domain.Friend
import cat.xlagunas.core.scheduler.CoroutineDispatchers
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import javax.inject.Inject

private val log = Logger.withTag("ContactRepositoryImpl")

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

        override fun getContacts(): Flow<List<Friend>> =
            flow {
                if (!cache.isCacheValid()) {
                    try {
                        updateContacts(remoteContactDataSource.fetchContacts())
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        log.w("Contact refresh failed, showing stored contacts", e)
                    }
                }
                emitAll(localContactDataSource.getContacts())
            }.flowOn(dispatchers.io)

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
