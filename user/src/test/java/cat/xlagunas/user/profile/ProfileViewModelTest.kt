package cat.xlagunas.user.profile

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import cat.xlagunas.core.navigation.Navigator
import cat.xlagunas.core.scheduler.CoroutineDispatchers
import cat.xlagunas.push.PushTokenDto
import cat.xlagunas.push.PushTokenRepository
import cat.xlagunas.user.User
import cat.xlagunas.user.auth.AuthenticationRepository
import io.reactivex.Completable
import io.reactivex.Flowable
import io.reactivex.plugins.RxJavaPlugins
import io.reactivex.processors.PublishProcessor
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val authenticationRepository = mock(AuthenticationRepository::class.java)
    private val pushTokenRepository = FakePushTokenRepository()
    private val testDispatcher = UnconfinedTestDispatcher()
    private val dispatchers = CoroutineDispatchers(testDispatcher, testDispatcher, testDispatcher)
    private val navigator = mock(Navigator::class.java)

    private val user = User(1L, "aUser", "First", "Last", "user@example.com", "", null)

    @Test
    fun givenUserUpdates_whenObservingUser_thenLatestUserEmitted() {
        val userUpdates = PublishProcessor.create<User>()
        `when`(authenticationRepository.getUser()).thenReturn(userUpdates)
        val viewModel = ProfileViewModel(authenticationRepository, pushTokenRepository, navigator, dispatchers)
        val emitted = mutableListOf<User>()

        viewModel.user.observeForever { emitted.add(it) }
        userUpdates.onNext(user)
        userUpdates.onNext(user.copy(firstName = "Updated"))

        assertThat(emitted).containsExactly(user, user.copy(firstName = "Updated"))
    }

    @Test
    fun whenLogout_thenInvalidatePushTokenLogoutAndNavigateToLogin() {
        `when`(authenticationRepository.getUser()).thenReturn(Flowable.never())
        val executed = mutableListOf<String>()
        pushTokenRepository.onInvalidate = { executed.add("invalidatePushToken") }
        `when`(authenticationRepository.logoutUser())
            .thenReturn(Completable.fromAction { executed.add("logoutUser") })
        `when`(navigator.navigateToLogin()).then { executed.add("navigateToLogin") }
        val viewModel = ProfileViewModel(authenticationRepository, pushTokenRepository, navigator, dispatchers)

        viewModel.logout()

        assertThat(executed).containsExactly("invalidatePushToken", "logoutUser", "navigateToLogin")
    }

    @Test
    fun givenLogoutSucceeds_whenLogout_thenInProgressThenNavigateToLogin() {
        `when`(authenticationRepository.getUser()).thenReturn(Flowable.never())
        `when`(authenticationRepository.logoutUser()).thenReturn(Completable.complete())
        val viewModel = ProfileViewModel(authenticationRepository, pushTokenRepository, navigator, dispatchers)
        val states = observeLogoutStates(viewModel)

        viewModel.logout()

        assertThat(states).containsExactly(LogoutState.Idle, LogoutState.InProgress)
        verify(navigator).navigateToLogin()
    }

    @Test
    fun givenPushTokenInvalidationFails_whenLogout_thenErrorAndNoLogout() {
        `when`(authenticationRepository.getUser()).thenReturn(Flowable.never())
        pushTokenRepository.onInvalidate = { throw IOException("Offline") }
        val viewModel = ProfileViewModel(authenticationRepository, pushTokenRepository, navigator, dispatchers)
        val states = observeLogoutStates(viewModel)

        val unhandledErrors = captureUnhandledRxErrors { viewModel.logout() }

        verify(authenticationRepository, never()).logoutUser()
        verify(navigator, never()).navigateToLogin()
        assertThat(states).containsExactly(LogoutState.Idle, LogoutState.InProgress, LogoutState.Error)
        assertThat(unhandledErrors).isEmpty()
    }

    @Test
    fun givenLogoutFails_whenLogout_thenErrorAndNoNavigation() {
        `when`(authenticationRepository.getUser()).thenReturn(Flowable.never())
        `when`(authenticationRepository.logoutUser()).thenReturn(Completable.error(IOException("Disk error")))
        val viewModel = ProfileViewModel(authenticationRepository, pushTokenRepository, navigator, dispatchers)
        val states = observeLogoutStates(viewModel)

        val unhandledErrors = captureUnhandledRxErrors { viewModel.logout() }

        verify(navigator, never()).navigateToLogin()
        assertThat(states).containsExactly(LogoutState.Idle, LogoutState.InProgress, LogoutState.Error)
        assertThat(unhandledErrors).isEmpty()
    }

    @Test
    fun givenLogoutFailed_whenRetrySucceeds_thenNavigateToLogin() {
        `when`(authenticationRepository.getUser()).thenReturn(Flowable.never())
        `when`(authenticationRepository.logoutUser())
            .thenReturn(Completable.error(IOException("Disk error")), Completable.complete())
        val viewModel = ProfileViewModel(authenticationRepository, pushTokenRepository, navigator, dispatchers)
        observeLogoutStates(viewModel)

        viewModel.logout()
        viewModel.logout()

        verify(navigator, times(1)).navigateToLogin()
    }

    @Test
    fun givenLogoutError_whenErrorShown_thenIdle() {
        `when`(authenticationRepository.getUser()).thenReturn(Flowable.never())
        `when`(authenticationRepository.logoutUser()).thenReturn(Completable.error(IOException("Disk error")))
        val viewModel = ProfileViewModel(authenticationRepository, pushTokenRepository, navigator, dispatchers)
        val states = observeLogoutStates(viewModel)
        viewModel.logout()

        viewModel.onLogoutErrorShown()

        assertThat(states.last()).isEqualTo(LogoutState.Idle)
    }

    @Test
    fun givenLogoutInProgress_whenLogoutAgain_thenSingleRequest() {
        `when`(authenticationRepository.getUser()).thenReturn(Flowable.never())
        pushTokenRepository.onInvalidate = { awaitCancellation() }
        val viewModel = ProfileViewModel(authenticationRepository, pushTokenRepository, navigator, dispatchers)
        observeLogoutStates(viewModel)

        viewModel.logout()
        viewModel.logout()

        assertThat(pushTokenRepository.invalidations).isEqualTo(1)
    }

    // Hand-written fake: the legacy test no longer mocks the suspend repository. Deleted in #132.
    private class FakePushTokenRepository : PushTokenRepository {
        var onInvalidate: suspend () -> Unit = {}
        var invalidations = 0
            private set

        override suspend fun invalidatePushToken() {
            invalidations++
            onInvalidate()
        }

        override suspend fun registerPushToken() = Unit

        override suspend fun addPushToken(token: PushTokenDto) = Unit

        override suspend fun registerPushToken(token: String) = Unit

        override fun markPushTokenAsRegistered() = Unit

        override fun isPushTokenRegistered(): Boolean = false
    }

    private fun observeLogoutStates(viewModel: ProfileViewModel): List<LogoutState> {
        val states = mutableListOf<LogoutState>()
        viewModel.logoutState.observeForever { states.add(it) }
        return states
    }

    private fun captureUnhandledRxErrors(block: () -> Unit): List<Throwable> {
        val errors = mutableListOf<Throwable>()
        RxJavaPlugins.setErrorHandler { errors.add(it) }
        try {
            block()
        } finally {
            RxJavaPlugins.reset()
        }
        return errors
    }
}
