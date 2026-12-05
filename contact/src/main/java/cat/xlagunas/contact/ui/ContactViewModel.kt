package cat.xlagunas.contact.ui

import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.liveData
import androidx.lifecycle.viewModelScope
import cat.xlagunas.contact.domain.ContactRepository
import cat.xlagunas.contact.domain.Friend
import cat.xlagunas.core.OpenForTesting
import cat.xlagunas.core.navigation.Navigator
import cat.xlagunas.core.persistence.AuthDataStore
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import javax.inject.Inject

private val log = Logger.withTag("ContactViewModel")

@OpenForTesting
class ContactViewModel
    @Inject
    constructor(
        private val contactRepository: ContactRepository,
        private val dataStore: AuthDataStore,
        private val navigator: Navigator,
    ) : ViewModel() {
        init {
            log.d("Creating ViewModel")
        }

        @OptIn(ExperimentalCoroutinesApi::class)
        val contacts: LiveData<Result<List<Friend>>> by lazy {
            dataStore.observeCurrentUserId()
                .onStart { log.d("Subscribed to contacts") }
                .onEach { log.d("Next user id: $it") }
                .flatMapLatest { contactRepository.getContacts() }
                .map { friends -> Result.success(friends) }
                .catch {
                    log.e("Error observing contacts", it)
                    emit(Result.failure(it))
                }
                .asLiveData(viewModelScope.coroutineContext)
        }

        fun findContact(searchTerm: String): LiveData<Result<List<Friend>>> {
            return liveData(viewModelScope.coroutineContext) {
                try {
                    emit(Result.success(contactRepository.searchContact(searchTerm)))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    log.e("Error searching contacts", e)
                    emit(Result.failure(e))
                }
            }
        }

        fun addContact(friend: Friend) {
            log.d("Requesting addContact to ${friend.friendId}")
            viewModelScope.launch {
                try {
                    contactRepository.requestFriendship(friend)
                    log.i("FriendshipRequest successful")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    log.e("FriendshipRequest error", e)
                }
            }
        }

        fun acceptContactRequest(friend: Friend) {
            viewModelScope.launch {
                try {
                    contactRepository.addContact(friend)
                    log.i("Added new contact")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    log.e("AddContact error", e)
                }
            }
        }

        fun rejectContactRequest(friend: Friend) {
            viewModelScope.launch {
                try {
                    contactRepository.rejectContact(friend)
                    log.i("Rejected contact")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    log.e("RejectContact error", e)
                }
            }
        }

        fun createCall(friends: List<Friend>) {
            val friend =
                friends.firstOrNull() ?: run {
                    log.w("Ignoring createCall without contacts")
                    return
                }
            navigator.requestCall(friend.friendId, friend.username)
        }

        override fun onCleared() {
            log.d("Calling onCleared $this")
            super.onCleared()
        }
    }
