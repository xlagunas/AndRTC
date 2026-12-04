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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@OpenForTesting
class ContactViewModel
    @Inject
    constructor(
        private val contactRepository: ContactRepository,
        private val dataStore: AuthDataStore,
        private val navigator: Navigator,
    ) : ViewModel() {
        init {
            Timber.d("Creating ViewModel")
        }

        @OptIn(ExperimentalCoroutinesApi::class)
        val contacts: LiveData<Result<List<Friend>>> by lazy {
            dataStore.observeCurrentUserId()
                .onStart { Timber.d("Subscribed to contacts") }
                .onEach { Timber.d("Next user id: $it") }
                .flatMapLatest { contactRepository.getContacts() }
                .map { friends -> Result.success(friends) }
                .catch {
                    Timber.e(it, "Error observing contacts")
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
                    Timber.e(e, "Error searching contacts")
                    emit(Result.failure(e))
                }
            }
        }

        fun addContact(friend: Friend) {
            Timber.d("Requesting addContact to ${friend.friendId}")
            viewModelScope.launch {
                try {
                    contactRepository.requestFriendship(friend)
                    Timber.i("FriendshipRequest successful")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    Timber.e(e, "FriendshipRequest error")
                }
            }
        }

        fun acceptContactRequest(friend: Friend) {
            viewModelScope.launch {
                try {
                    contactRepository.addContact(friend)
                    Timber.i("Added new contact")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    Timber.e(e, "AddContact error")
                }
            }
        }

        fun rejectContactRequest(friend: Friend) {
            viewModelScope.launch {
                try {
                    contactRepository.rejectContact(friend)
                    Timber.i("Rejected contact")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    Timber.e(e, "RejectContact error")
                }
            }
        }

        fun createCall(friends: List<Friend>) {
            val friend =
                friends.firstOrNull() ?: run {
                    Timber.w("Ignoring createCall without contacts")
                    return
                }
            navigator.requestCall(friend.friendId, friend.username)
        }

        override fun onCleared() {
            Timber.d("Calling onCleared $this")
            super.onCleared()
        }
    }
