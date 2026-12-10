package cat.xlagunas.contact.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cat.xlagunas.contact.domain.ContactRepository
import cat.xlagunas.contact.domain.Friend
import cat.xlagunas.core.OpenForTesting
import cat.xlagunas.core.navigation.Navigator
import cat.xlagunas.core.persistence.AuthDataStore
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

private val log = Logger.withTag("ContactViewModel")

@OptIn(ExperimentalCoroutinesApi::class)
@OpenForTesting
class ContactViewModel
    @Inject
    constructor(
        private val contactRepository: ContactRepository,
        private val dataStore: AuthDataStore,
        private val navigator: Navigator,
    ) : ViewModel() {
        private val contactsState: Flow<ContactListState> =
            dataStore.observeCurrentUserId()
                .onStart { log.d("Subscribed to contacts") }
                .onEach { log.d("Next user id: $it") }
                .flatMapLatest {
                    flow {
                        try {
                            contactRepository.refreshContactsIfStale()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Throwable) {
                            log.w("Contact refresh failed, showing stored contacts", e)
                        }
                        emitAll(contactRepository.observeContacts())
                    }
                }
                .map<_, ContactListState> { friends -> ContactListState.Loaded(friends) }
                .catch {
                    log.e("Error observing contacts", it)
                    emit(ContactListState.Error(it))
                }
                .onStart { emit(ContactListState.Loading) }

        private val searchState = MutableStateFlow<SearchState>(SearchState.Inactive)

        // A blank query cancels the search in flight (see clearSearch).
        private val searchRequests = MutableSharedFlow<String>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

        /**
         * The search results while a search is active, otherwise the user's contacts. Search results
         * take the relationship status stored for the same friend, so a request sent from the
         * results shows up in them.
         */
        val contactList: StateFlow<ContactListState> =
            combine(contactsState, searchState) { contacts, search ->
                when (search) {
                    SearchState.Inactive -> contacts
                    is SearchState.Active -> search.state.withStoredStatus(contacts)
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ContactListState.Loading)

        init {
            log.d("Creating ViewModel")
            searchRequests
                .flatMapLatest { query -> if (query.isBlank()) emptyFlow() else flow { emit(runSearch(query)) } }
                .onEach { searchState.value = SearchState.Active(it) }
                .launchIn(viewModelScope)
        }

        fun search(query: String) {
            if (query.isBlank()) {
                clearSearch()
                return
            }
            searchState.value = SearchState.Active(ContactListState.Loading)
            searchRequests.tryEmit(query)
        }

        fun clearSearch() {
            searchState.value = SearchState.Inactive
            searchRequests.tryEmit("")
        }

        private fun ContactListState.withStoredStatus(contacts: ContactListState): ContactListState {
            if (this !is ContactListState.Loaded || contacts !is ContactListState.Loaded) return this
            val storedStatus = contacts.friends.associate { it.friendId to it.relationshipStatus }
            return ContactListState.Loaded(
                friends.map { friend -> storedStatus[friend.friendId]?.let { friend.copy(relationshipStatus = it) } ?: friend },
            )
        }

        private suspend fun runSearch(query: String): ContactListState =
            try {
                ContactListState.Loaded(contactRepository.searchContact(query))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                log.e("Error searching contacts", e)
                ContactListState.Error(e)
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

        private sealed interface SearchState {
            data object Inactive : SearchState

            data class Active(val state: ContactListState) : SearchState
        }
    }
