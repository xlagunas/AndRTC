package cat.xlagunas.conference.ui

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import cat.xlagunas.conference.domain.CallTarget
import cat.xlagunas.conference.domain.MediaRequest
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.http.FakeBackend
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test

class ConferenceViewModelMediaStateTest {
    @get:Rule
    val rule = CoreTestRule()

    @get:Rule
    val backend = FakeBackend()

    private val harness = ConferenceCoreHarness(backend, rule)
    private val signaling = harness.signaling
    private val repository = harness.repository
    private val viewModel = harness.viewModel(CallTarget.Incoming("room"))

    @After
    fun tearDown() {
        harness.close()
    }

    @Test
    fun givenNoStart_thenLocalVideoIsIdle() =
        runTest(rule.testDispatcher) {
            viewModel.localVideo.test {
                assertThat(awaitItem()).isEqualTo(LocalVideoState.Idle)
            }
        }

    @Test
    fun givenStart_thenLocalVideoReady() =
        runTest(rule.testDispatcher) {
            viewModel.localVideo.test {
                assertThat(awaitItem()).isEqualTo(LocalVideoState.Idle)
                viewModel.onStart(MediaRequest(audio = false, video = false))
                assertThat(awaitItem()).isEqualTo(LocalVideoState.Ready(repository.localSink))
            }
        }

    @Test
    fun givenStart_thenAudioAndVideoStartedBeforeJoiningTheRoom() =
        runTest(rule.testDispatcher) {
            viewModel.onStart(MediaRequest(audio = true, video = true))

            assertThat(repository.events).containsExactly("startLocalMedia:audio=true,video=true", "joinRoom:room")
        }
}
