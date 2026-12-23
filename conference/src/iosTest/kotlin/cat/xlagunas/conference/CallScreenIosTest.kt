package cat.xlagunas.conference

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import assertk.assertThat
import assertk.assertions.isEqualTo
import cat.xlagunas.conference.domain.CallContact
import cat.xlagunas.conference.domain.CallPhase
import cat.xlagunas.conference.ui.CallScreenContent
import cat.xlagunas.conference.ui.CallUiState
import cat.xlagunas.conference.ui.callScreenTestTexts
import kotlin.test.Test

/** Renders the call screen on iOS, without videos; its look is covered by the Android screenshots. */
@OptIn(ExperimentalTestApi::class)
class CallScreenIosTest {
    @Test
    fun givenRinging_whenHangUpClicked_thenHangsUp() =
        runComposeUiTest {
            var hangUps = 0
            setContent {
                CallScreenContent(
                    state = CallUiState(phase = CallPhase.Ringing, contact = CallContact(10, "Jordi", "jordi")),
                    elapsed = "00:00",
                    remoteCount = 0,
                    texts = callScreenTestTexts,
                    localVideo = {},
                    remoteVideo = { _, _ -> },
                    onToggleControls = {},
                    onToggleMic = {},
                    onToggleCamera = {},
                    onFlipCamera = {},
                    onHangUp = { hangUps++ },
                    animateRecDot = false,
                )
            }

            onNodeWithText("Jordi").assertIsDisplayed()
            onNodeWithTag("call_hang_up_button").performClick()
            waitForIdle()

            assertThat(hangUps).isEqualTo(1)
        }
}
