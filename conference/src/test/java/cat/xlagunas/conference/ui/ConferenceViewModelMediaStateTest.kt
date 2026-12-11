package cat.xlagunas.conference.ui

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import cat.xlagunas.conference.domain.MediaRequest
import cat.xlagunas.test.utils.CoreTestRule
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.webrtc.EglBase

class ConferenceViewModelMediaStateTest {
    @get:Rule
    val rule = CoreTestRule()

    private val signaling = FakeSignaling()
    private val repository = FakeConferenceRepository(signaling.newSession.flow())
    private val viewModel =
        ConferenceViewModel(
            conferenceRepository = repository,
            renderers = repository,
            eglContext = EglBase.Context { 0L },
            signaling = signaling,
            roomId = "room",
            dispatchers = rule.dispatchers,
        )

    @Test
    fun givenNoRequest_thenRequestedMediaIsNone() =
        runTest(rule.testDispatcher) {
            viewModel.requestedMedia.test {
                assertThat(awaitItem()).isEqualTo(MediaRequestState.None)
            }
        }

    @Test
    fun givenRequestMedia_thenRequested_andAfterHandled_thenNone() =
        runTest(rule.testDispatcher) {
            val request = MediaRequest(audio = true, video = false)

            viewModel.requestedMedia.test {
                assertThat(awaitItem()).isEqualTo(MediaRequestState.None)
                viewModel.requestMedia(request)
                assertThat(awaitItem()).isEqualTo(MediaRequestState.Requested(request))
                viewModel.onMediaRequestHandled()
                assertThat(awaitItem()).isEqualTo(MediaRequestState.None)
            }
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
