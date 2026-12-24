package cat.xlagunas.conference.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import cat.xlagunas.conference.domain.CallContact
import cat.xlagunas.conference.domain.CallPhase
import cat.xlagunas.conference.domain.EndReason
import cat.xlagunas.test.utils.RecordingPictureLoader
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CallScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var toggleControlsCalls = 0
    private var hangUpCalls = 0

    private fun setContent(state: CallUiState) {
        composeRule.setContent {
            CallScreenContent(
                state = state,
                elapsed = "01:05",
                remoteCount = 1,
                texts = callScreenTestTexts,
                localVideo = { modifier -> Box(modifier) },
                remoteVideo = { _, modifier -> Box(modifier) },
                onToggleControls = { toggleControlsCalls++ },
                onToggleMic = {},
                onToggleCamera = {},
                onFlipCamera = {},
                onHangUp = { hangUpCalls++ },
                animateRecDot = false,
            )
        }
    }

    @Test
    fun givenInCall_whenTapVideo_thenToggleControlsCalled() {
        setContent(CallUiState(phase = IN_CALL, contact = JORDI))

        composeRule.onNodeWithTag("call_video").performClick()

        assertThat(toggleControlsCalls).isEqualTo(1)
    }

    @Test
    fun givenInCall_whenTapHangUp_thenHangUpCalled() {
        setContent(CallUiState(phase = IN_CALL, contact = JORDI))

        composeRule.onNodeWithContentDescription("Hang up").performClick()

        assertThat(hangUpCalls).isEqualTo(1)
    }

    @Test
    fun givenControlsHidden_whenTapVideo_thenToggleControlsCalled() {
        setContent(CallUiState(phase = IN_CALL, contact = JORDI, controlsVisible = false))

        composeRule.onNodeWithTag("call_video").performClick()

        assertThat(toggleControlsCalls).isEqualTo(1)
    }

    @Test
    fun givenContactWithPicture_whenRinging_thenAsksForIt() {
        RecordingPictureLoader(RuntimeEnvironment.getApplication()).use { pictures ->
            val contact = JORDI.copy(imageUrl = "https://example.com/jordi.png")

            setContent(CallUiState(phase = CallPhase.Ringing, contact = contact))
            composeRule.waitForIdle()

            assertThat(pictures.requested).containsExactly("https://example.com/jordi.png")
        }
    }

    @Test
    fun givenNoAnswer_thenShowsNoAnswerMessage() {
        setContent(CallUiState(phase = CallPhase.Ended(EndReason.NoAnswer), contact = JORDI))

        composeRule.onNodeWithText("No answer").assertExists()
    }

    @Test
    fun givenNoAnswer_whenMessageDelayPasses_thenCloses() {
        var closeCalls = 0
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CloseWhenEnded(phase = CallPhase.Ended(EndReason.NoAnswer), onClose = { closeCalls++ })
        }

        composeRule.mainClock.advanceTimeBy(CALL_FAILED_MESSAGE_MS - 100)
        assertThat(closeCalls).isEqualTo(0)

        composeRule.mainClock.advanceTimeBy(200)
        assertThat(closeCalls).isEqualTo(1)
    }

    private companion object {
        val JORDI = CallContact(id = 10, name = "Jordi Puig", username = "jordi")
        val IN_CALL = CallPhase.InCall(startedAt = Instant.fromEpochSeconds(0))
    }
}
