package cat.xlagunas.call

import androidx.lifecycle.viewModelScope
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import cat.xlagunas.core.navigation.Navigator
import cat.xlagunas.test.utils.CoreTestRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.mockito.Mockito.doThrow
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class CallViewModelTest {
    private val navigator = mock(Navigator::class.java)

    @get:Rule
    val rule = CoreTestRule()

    @Test
    fun whenCreateCall_thenStartCallWithCreatedRoom() =
        runTest(rule.testDispatcher) {
            val viewModel = givenViewModel(FakeCallRepository { Call("theRoomId") })

            viewModel.state.test {
                assertThat(awaitItem()).isEqualTo(CallState.Idle)

                viewModel.createCall(listOf(5L, 6L))

                assertThat(awaitItem()).isEqualTo(CallState.Creating)
                assertThat(awaitItem()).isEqualTo(CallState.Started)
                verify(navigator).startCall("theRoomId")
            }
        }

    @Test
    fun givenCreateCallFails_whenCreateCall_thenErrorAndNoNavigation() =
        runTest(rule.testDispatcher) {
            val viewModel = givenViewModel(FakeCallRepository { throw IOException("No connection") })

            viewModel.state.test {
                assertThat(awaitItem()).isEqualTo(CallState.Idle)

                viewModel.createCall(listOf(5L))

                assertThat(awaitItem()).isEqualTo(CallState.Creating)
                assertThat(awaitItem()).isEqualTo(CallState.Error)
                verifyNoInteractions(navigator)
            }
        }

    @Test
    fun givenStartCallFails_whenCreateCall_thenStartedWithoutRetry() =
        runTest(rule.testDispatcher) {
            val repository = FakeCallRepository { Call("theRoomId") }
            doThrow(IllegalStateException("No activity")).`when`(navigator).startCall("theRoomId")
            val viewModel = givenViewModel(repository)

            viewModel.state.test {
                assertThat(awaitItem()).isEqualTo(CallState.Idle)

                viewModel.createCall(listOf(5L))

                // The call already exists on the backend, so offering Retry would create a second one
                assertThat(awaitItem()).isEqualTo(CallState.Creating)
                assertThat(awaitItem()).isEqualTo(CallState.Started)
                assertThat(repository.requestedContacts).containsExactly(listOf(5L))
            }
        }

    @Test
    fun givenCreateCallFailed_whenRetrySucceeds_thenStartCall() =
        runTest(rule.testDispatcher) {
            var calls = 0
            val viewModel =
                givenViewModel(
                    FakeCallRepository {
                        if (calls++ == 0) throw IOException("No connection") else Call("theRoomId")
                    },
                )

            viewModel.state.test {
                assertThat(awaitItem()).isEqualTo(CallState.Idle)

                viewModel.createCall(listOf(5L))
                assertThat(awaitItem()).isEqualTo(CallState.Creating)
                assertThat(awaitItem()).isEqualTo(CallState.Error)

                viewModel.createCall(listOf(5L))
                assertThat(awaitItem()).isEqualTo(CallState.Creating)
                assertThat(awaitItem()).isEqualTo(CallState.Started)
                verify(navigator).startCall("theRoomId")
            }
        }

    @Test
    fun givenCallBeingCreated_whenCreateCallAgain_thenSingleRequest() =
        runTest(rule.testDispatcher) {
            val pendingCall = CompletableDeferred<Call>()
            val repository = FakeCallRepository { pendingCall.await() }
            val viewModel = givenViewModel(repository)

            viewModel.createCall(listOf(5L))
            viewModel.createCall(listOf(5L))

            assertThat(repository.requestedContacts).hasSize(1)
        }

    @Test
    fun givenViewModelClearedWhileCreatingCall_whenCallCreated_thenStillStartCall() =
        runTest(rule.testDispatcher) {
            val pendingCall = CompletableDeferred<Call>()
            val viewModel = givenViewModel(FakeCallRepository { pendingCall.await() })

            viewModel.createCall(listOf(5L))
            // Simulates the confirmation dialog being dismissed right after confirming
            viewModel.viewModelScope.cancel()
            pendingCall.complete(Call("theRoomId"))

            verify(navigator).startCall("theRoomId")
        }

    @Test
    fun whenCreateCall_thenRequestedContactsPassedToRepository() =
        runTest(rule.testDispatcher) {
            val repository = FakeCallRepository { Call("theRoomId") }
            val viewModel = givenViewModel(repository)

            viewModel.createCall(listOf(5L, 6L))

            assertThat(repository.requestedContacts).containsExactly(listOf(5L, 6L))
        }

    private fun givenViewModel(repository: CallRepository) = CallViewModel(repository, navigator, rule.testDispatcher)

    private class FakeCallRepository(private val onCreateCall: suspend () -> Call) : CallRepository {
        val requestedContacts = mutableListOf<List<Long>>()

        override suspend fun createCall(contacts: List<Long>): Call {
            requestedContacts.add(contacts)
            return onCreateCall()
        }

        override suspend fun acceptCall(callId: Long) = Unit

        override suspend fun rejectCall(callId: Long) = Unit
    }
}
