package cat.xlagunas.contact.ui.add

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cat.xlagunas.contact.domain.ContactRepository
import cat.xlagunas.contact.domain.Friend
import cat.xlagunas.contact.ui.ActionState
import cat.xlagunas.core.OpenForTesting
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private val log = Logger.withTag("AddContactViewModel")

@OptIn(ExperimentalCoroutinesApi::class)
@OpenForTesting
class AddContactViewModel
    @Inject
    constructor(
        private val contactRepository: ContactRepository,
    ) : ViewModel() {
        private val _query = MutableStateFlow("")
        val query: StateFlow<String> = _query.asStateFlow()

        private val _actionState = MutableStateFlow<ActionState<AddContactAction>>(ActionState.Idle)
        val actionState: StateFlow<ActionState<AddContactAction>> = _actionState.asStateFlow()

        // Gives every failure its own id. Only touched from the main thread.
        private var failureCount = 0L

        private val searchPhase = MutableStateFlow<SearchPhase>(SearchPhase.Idle)

        // A blank query cancels the search in flight.
        private val searchRequests = MutableSharedFlow<String>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

        private val storedStatus: Flow<Map<Long, String>> =
            contactRepository.observeContacts()
                .map { friends -> friends.associate { it.friendId to it.relationshipStatus } }
                .catch {
                    log.e("Error observing contacts", it)
                    emit(emptyMap())
                }

        /**
         * The search results take the relationship status stored for the same friend, so a request
         * sent from the results shows up in them.
         */
        val searchState: StateFlow<AddContactSearchState> =
            combine(searchPhase, storedStatus) { phase, stored ->
                when (phase) {
                    SearchPhase.Idle -> AddContactSearchState.Idle
                    SearchPhase.Loading -> AddContactSearchState.Loading
                    is SearchPhase.Found ->
                        AddContactSearchState.Results(
                            phase.friends.map { found ->
                                val friend = stored[found.friendId]?.let { found.copy(relationshipStatus = it) } ?: found
                                SearchResult(friend, searchResultStatus(friend.relationshipStatus))
                            },
                        )
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AddContactSearchState.Idle)

        init {
            searchRequests
                .flatMapLatest { query -> if (query.isBlank()) emptyFlow() else flow { emit(runSearch(query)) } }
                .onEach { searchPhase.value = it }
                .launchIn(viewModelScope)
        }

        fun onQueryChange(query: String) {
            _query.value = query
            if (query.isBlank()) cancelSearch()
        }

        fun search() {
            val query = _query.value
            if (query.isBlank()) return
            searchPhase.value = SearchPhase.Loading
            searchRequests.tryEmit(query)
        }

        fun addContact(friend: Friend) {
            val action = AddContactAction.Add(friend)
            if (_actionState.value == ActionState.InProgress(action)) return
            log.d("Requesting addContact to ${friend.friendId}")
            _actionState.value = ActionState.InProgress(action)
            viewModelScope.launch {
                try {
                    contactRepository.requestFriendship(friend)
                    log.i("FriendshipRequest successful")
                    _actionState.compareAndSet(ActionState.InProgress(action), ActionState.Idle)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    log.e("FriendshipRequest error", e)
                    // Only if this add is still the current action: a dismissed sheet or a newer action wins.
                    _actionState.compareAndSet(ActionState.InProgress(action), failed(action))
                }
            }
        }

        /** Clears a failed action once its error was shown, running it again when [retry] is true. */
        fun onErrorHandled(retry: Boolean) {
            val failed = _actionState.value as? ActionState.Failed ?: return
            _actionState.value = ActionState.Idle
            if (!retry) return
            when (val action = failed.action) {
                is AddContactAction.Search -> {
                    _query.value = action.query
                    search()
                }
                is AddContactAction.Add -> addContact(action.friend)
            }
        }

        fun onSheetDismissed() {
            _query.value = ""
            cancelSearch()
            _actionState.value = ActionState.Idle
        }

        private fun cancelSearch() {
            searchPhase.value = SearchPhase.Idle
            searchRequests.tryEmit("")
        }

        private suspend fun runSearch(query: String): SearchPhase =
            try {
                SearchPhase.Found(contactRepository.searchContact(query))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                log.e("Error searching contacts", e)
                // Set before the state goes back to Idle, so whoever sees Idle also sees the failure.
                // An add in flight keeps its InProgress state, so its guard and its result still apply.
                _actionState.update { if (it is ActionState.InProgress) it else failed(AddContactAction.Search(query)) }
                SearchPhase.Idle
            }

        private fun <A> failed(action: A): ActionState.Failed<A> = ActionState.Failed(action, ++failureCount)

        private sealed interface SearchPhase {
            data object Idle : SearchPhase

            data object Loading : SearchPhase

            data class Found(val friends: List<Friend>) : SearchPhase
        }
    }
