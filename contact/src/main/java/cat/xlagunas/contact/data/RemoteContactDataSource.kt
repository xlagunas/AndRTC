package cat.xlagunas.contact.data

import cat.xlagunas.contact.domain.ContactDataSource
import cat.xlagunas.contact.domain.Friend
import cat.xlagunas.core.OpenForTesting
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

@OpenForTesting
class RemoteContactDataSource
    @Inject
    constructor(
        private val contactsApi: ContactsApi,
        private val friendConverter: FriendConverter,
    ) : ContactDataSource {
        override suspend fun searchContacts(searchTerm: String): List<Friend> {
            return contactsApi.searchContact(searchTerm).map(friendConverter::toFriend)
        }

        override suspend fun acceptContact(friend: Friend) {
            contactsApi.acceptContact(friend.friendId)
        }

        override suspend fun rejectContact(friend: Friend) {
            contactsApi.rejectContact(friend.friendId)
        }

        override suspend fun requestFriendship(friend: Friend) {
            contactsApi.addContact(friend.friendId)
        }

        override fun getContacts(): Flow<List<Friend>> = flow { emit(fetchContacts()) }

        suspend fun fetchContacts(): List<Friend> {
            return contactsApi.listContacts().map(friendConverter::toFriend)
        }
    }
