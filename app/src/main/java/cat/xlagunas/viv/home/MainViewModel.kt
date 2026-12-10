package cat.xlagunas.viv.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cat.xlagunas.core.navigation.Navigator
import cat.xlagunas.user.User
import cat.xlagunas.user.auth.AuthenticationRepository
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

private val log = Logger.withTag("MainViewModel")

class MainViewModel
    @Inject
    constructor(
        private val authenticationRepository: AuthenticationRepository,
        private val navigator: Navigator,
    ) : ViewModel() {
        fun navigateToContacts() {
            navigator.navigateToContacts()
        }

        private val _startResolved = MutableStateFlow(false)

        /** True once the launch destination (Log in or contacts) has been decided; the splash waits for it. */
        val startResolved: StateFlow<Boolean> = _startResolved

        /** Lands logged-out users on Log in and logged-in users on contacts. */
        fun resolveStartDestination() {
            viewModelScope.launch {
                val loggedIn =
                    try {
                        authenticationRepository.isUserLoggedIn().first()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        log.e("Error checking login status", e)
                        false
                    }
                _startResolved.value = true
                when (loggedIn) {
                    true -> navigator.navigateToContacts()
                    false -> navigator.navigateToLogin()
                }
            }
        }

        fun navigateToProfile() {
            viewModelScope.launch {
                // isUserLoggedIn() never completes: take only the current value so later login
                // status changes don't trigger stale navigations
                val loggedIn =
                    try {
                        authenticationRepository.isUserLoggedIn().first()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        log.e("Error checking login status", e)
                        false
                    }
                when (loggedIn) {
                    true -> navigator.navigateToProfile()
                    false -> navigator.navigateToLogin()
                }
            }
        }

        /** The logged-in user shown as the top bar avatar; null while logged out or not loaded yet. */
        @OptIn(ExperimentalCoroutinesApi::class)
        val currentUser: StateFlow<User?> =
            authenticationRepository
                .isUserLoggedIn()
                .flatMapLatest { loggedIn -> if (loggedIn) authenticationRepository.getUser() else flowOf(null) }
                .catch { log.e("Error observing the current user", it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        val session: StateFlow<SessionState> =
            authenticationRepository
                .isUserLoggedIn()
                .map<_, SessionState> { if (it) SessionState.LoggedIn else SessionState.LoggedOut }
                .catch { log.e("Error observing login status", it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SessionState.Unknown)
    }
