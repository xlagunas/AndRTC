package cat.xlagunas.viv.home

import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import cat.xlagunas.core.navigation.Navigator
import cat.xlagunas.user.auth.AuthenticationRepository
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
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

        val isUserLoggedIn: LiveData<Boolean> =
            authenticationRepository
                .isUserLoggedIn()
                .catch { log.e("Error observing login status", it) }
                .asLiveData()
    }
