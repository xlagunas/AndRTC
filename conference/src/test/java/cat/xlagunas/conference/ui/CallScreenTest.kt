package cat.xlagunas.conference.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import assertk.assertThat
import assertk.assertions.isEqualTo
import cat.xlagunas.conference.ComponentActivityRegistrationRule
import cat.xlagunas.conference.domain.CallContact
import cat.xlagunas.conference.domain.CallPhase
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CallScreenTest {
    private val composeRule = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(ComponentActivityRegistrationRule()).around(composeRule)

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

    private companion object {
        val JORDI = CallContact(id = 10, name = "Jordi Puig", username = "jordi")
        val IN_CALL = CallPhase.InCall(startedAt = Instant.fromEpochSeconds(0))
    }
}
