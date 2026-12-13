package cat.xlagunas.contact.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cat.xlagunas.contact.domain.ContactRepository
import cat.xlagunas.contact.domain.Friend
import cat.xlagunas.contact.ui.home.ContactAction
import cat.xlagunas.contact.ui.home.CurrentUser
import cat.xlagunas.core.OpenForTesting
import cat.xlagunas.core.message.AppMessage
import cat.xlagunas.core.message.AppMessages
import cat.xlagunas.core.navigation.Navigator
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.core.persistence.db.UserDao
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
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
        private val userDao: UserDao,
        private val navigator: Navigator,
        private val appMessages: AppMessages,
    ) : ViewModel() {
        private val _query = MutableStateFlow("")
        val query: StateFlow<String> = _query.asStateFlow()

        private val _actionState = MutableStateFlow<ActionState<ContactAction>>(ActionState.Idle)
        val actionState: StateFlow<ActionState<ContactAction>> = _actionState.asStateFlow()

        /** A message posted by another screen (e.g. the login welcome) to show here once. */
        val message: StateFlow<AppMessage?> = appMessages.pending

        // Gives every failure its own id. Only touched from the main thread.
        private var failureCount = 0L

        /** Every stored friend of the current user, unfiltered: the screen filters them by [query]. */
        val contactList: StateFlow<ContactListState> =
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
                            // Set before the stored contacts are emitted. An action in flight keeps its state, so its guard and its result still apply.
                            _actionState.update { if (it is ActionState.InProgress) it else failed(ContactAction.Refresh) }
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
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ContactListState.Loading)

        val currentUser: StateFlow<CurrentUser?> =
            userDao.observeUser()
                .map { user ->
                    user?.let {
                        CurrentUser(
                            displayName = "${it.firstName} ${it.lastName}".trim().ifBlank { it.username },
                            username = it.username,
                        )
                    }
                }
                .catch {
                    log.e("Error observing the current user", it)
                    emit(null)
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        init {
            log.d("Creating ViewModel")
        }

        fun onQueryChange(query: String) {
            _query.value = query
        }

        fun acceptContactRequest(friend: Friend) {
            runAction(
                ContactAction.Accept(friend),
                // hardcoded-ok: log message
                success = "Added new contact",
                // hardcoded-ok: log message
                failure = "AddContact error",
            ) {
                contactRepository.addContact(friend)
            }
        }

        fun rejectContactRequest(friend: Friend) {
            runAction(
                ContactAction.Reject(friend),
                // hardcoded-ok: log message
                success = "Rejected contact",
                // hardcoded-ok: log message
                failure = "RejectContact error",
            ) {
                contactRepository.rejectContact(friend)
            }
        }

        fun createCall(friends: List<Friend>) {
            val friend =
                friends.firstOrNull() ?: run {
                    log.w("Ignoring createCall without contacts")
                    return
                }
            navigator.startCall(friend.friendId, friend.name, friend.username)
        }

        fun openProfile() {
            navigator.navigateToProfile()
        }

        fun onMessageShown(message: AppMessage) {
            appMessages.consume(message)
        }

        /** Clears a failed action once its error was shown, running it again when [retry] is true. */
        fun onErrorHandled(retry: Boolean) {
            val failed = _actionState.value as? ActionState.Failed ?: return
            _actionState.value = ActionState.Idle
            if (!retry) return
            when (val action = failed.action) {
                is ContactAction.Accept -> acceptContactRequest(action.friend)
                is ContactAction.Reject -> rejectContactRequest(action.friend)
                ContactAction.Refresh -> retryRefresh()
            }
        }

        private fun retryRefresh() {
            val action = ActionState.InProgress(ContactAction.Refresh)
            _actionState.value = action
            viewModelScope.launch {
                try {
                    contactRepository.forceUpdate()
                    _actionState.compareAndSet(action, ActionState.Idle)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    log.w("Contact refresh failed, showing stored contacts", e)
                    _actionState.compareAndSet(action, failed(ContactAction.Refresh))
                }
            }
        }

        private fun runAction(
            action: ContactAction,
            success: String,
            failure: String,
            block: suspend () -> Unit,
        ) {
            if (_actionState.value == ActionState.InProgress(action)) return
            _actionState.value = ActionState.InProgress(action)
            viewModelScope.launch {
                try {
                    block()
                    log.i(success)
                    _actionState.compareAndSet(ActionState.InProgress(action), ActionState.Idle)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    log.e(failure, e)
                    // Only if this action is still the current one: a newer action wins.
                    _actionState.compareAndSet(ActionState.InProgress(action), failed(action))
                }
            }
        }

        private fun <A> failed(action: A): ActionState.Failed<A> = ActionState.Failed(action, ++failureCount)

        override fun onCleared() {
            log.d("Calling onCleared $this")
            super.onCleared()
        }
    }
