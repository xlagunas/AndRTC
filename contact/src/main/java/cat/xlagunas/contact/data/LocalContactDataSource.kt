package cat.xlagunas.contact.data

import cat.xlagunas.contact.data.Relationship.ACCEPTED
import cat.xlagunas.contact.data.Relationship.REQUESTED
import cat.xlagunas.contact.domain.ContactDataSource
import cat.xlagunas.contact.domain.Friend
import cat.xlagunas.core.OpenForTesting
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.core.persistence.db.FriendDao
import cat.xlagunas.core.persistence.db.FriendEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

@OpenForTesting
class LocalContactDataSource
    @Inject
    constructor(
        private val friendDao: FriendDao,
        private val dataStore: AuthDataStore,
        private val friendConverter: FriendConverter,
    ) : ContactDataSource {
        override suspend fun requestFriendship(friend: Friend) {
            friendDao.insert(updateRelationship(friend, REQUESTED))
        }

        override suspend fun searchContacts(searchTerm: String): List<Friend> {
            throw UnsupportedOperationException("So far we don't need to search locally")
        }

        override fun getContacts(): Flow<List<Friend>> {
            return friendDao.observeUserFriends(dataStore.getCurrentUserId())
                .map { friendConverter.toFriendList(it) }
        }

        suspend fun updateContacts(contactList: List<Friend>) {
            val userId = dataStore.getCurrentUserId()
            friendDao.overrideContacts(userId, contactList.map { friendConverter.toFriendEntity(it, userId) })
        }

        override suspend fun acceptContact(friend: Friend) {
            friendDao.insert(updateRelationship(friend, ACCEPTED))
        }

        override suspend fun rejectContact(friend: Friend) {
            friendDao.delete(friendConverter.toFriendEntity(friend, dataStore.getCurrentUserId()))
        }

        private fun updateRelationship(
            friend: Friend,
            relationship: Relationship,
        ): FriendEntity {
            val updatedRelationship = friendConverter.updateRelationship(friend, relationship)
            return friendConverter.toFriendEntity(updatedRelationship, dataStore.getCurrentUserId())
        }
    }
