package cat.xlagunas.conference.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import cat.xlagunas.conference.ComponentActivityRegistrationRule
import cat.xlagunas.conference.captureVivScreenshot
import cat.xlagunas.conference.domain.CallContact
import cat.xlagunas.conference.domain.CallPhase
import cat.xlagunas.conference.domain.EndReason
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.time.Instant

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h900dp")
class CallScreenScreenshotTest {
    private val composeRule = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(ComponentActivityRegistrationRule()).around(composeRule)

    private fun capture(
        name: String,
        state: CallUiState,
        remoteCount: Int = 0,
        elapsed: String = "00:00",
    ) {
        // Robolectric cannot read this dynamic feature's resources, so the copy is passed in.
        composeRule.captureVivScreenshot(name = name, darkTheme = true) {
            CallScreenContent(
                state = state,
                elapsed = elapsed,
                remoteCount = remoteCount,
                texts = callScreenTestTexts,
                localVideo = { modifier -> Box(modifier.background(LOCAL_VIDEO)) },
                remoteVideo = { index, modifier -> Box(modifier.background(REMOTE_VIDEO[index % REMOTE_VIDEO.size])) },
                onToggleControls = {},
                onToggleMic = {},
                onToggleCamera = {},
                onFlipCamera = {},
                onHangUp = {},
                animateRecDot = false,
            )
        }
    }

    @Test
    fun givenRinging_thenMatchesBaseline() {
        capture("call_ringing", CallUiState(phase = CallPhase.Ringing, contact = JORDI))

        composeRule.onNodeWithTag("call_ringing").assertExists()
    }

    @Test
    fun givenInCall_thenMatchesBaseline() {
        capture("call_in_call", CallUiState(phase = IN_CALL, contact = JORDI), remoteCount = 1, elapsed = "01:05")

        composeRule.onNodeWithTag("call_elapsed").assertExists()
    }

    @Test
    fun givenControlsHidden_thenMatchesBaseline() {
        capture(
            "call_controls_hidden",
            CallUiState(phase = IN_CALL, contact = JORDI, controlsVisible = false),
            remoteCount = 1,
            elapsed = "01:05",
        )

        composeRule.onNodeWithTag("call_controls").assertDoesNotExist()
    }

    @Test
    fun givenMicAndCameraOff_thenMatchesBaseline() {
        capture(
            "call_mic_camera_off",
            CallUiState(phase = IN_CALL, contact = JORDI, micOn = false, cameraOn = false),
            remoteCount = 1,
            elapsed = "01:05",
        )

        composeRule.onNodeWithTag("call_controls").assertExists()
    }

    @Test
    fun givenFailed_thenMatchesBaseline() {
        capture("call_failed", CallUiState(phase = CallPhase.Ended(EndReason.Failed), contact = JORDI))

        composeRule.onNodeWithText("Couldn't start the call").assertExists()
    }

    @Test
    fun givenNoAnswer_thenMatchesBaseline() {
        capture("call_no_answer", CallUiState(phase = CallPhase.Ended(EndReason.NoAnswer), contact = JORDI))

        composeRule.onNodeWithText("No answer").assertExists()
    }

    @Test
    fun givenThreePartyCall_thenMatchesBaseline() {
        capture("call_three_party", CallUiState(phase = IN_CALL, contact = JORDI), remoteCount = 3, elapsed = "12:34")

        composeRule.onNodeWithTag("call_controls").assertExists()
    }

    private companion object {
        val JORDI = CallContact(id = 10, name = "Jordi Puig", username = "jordi")
        val IN_CALL = CallPhase.InCall(startedAt = Instant.fromEpochSeconds(0))
        val LOCAL_VIDEO = Color(0xFF3A4A5A)
        val REMOTE_VIDEO = listOf(Color(0xFF5A3A4A), Color(0xFF4A5A3A))
    }
}
