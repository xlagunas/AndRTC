package cat.xlagunas.designsystem.components

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import assertk.assertThat
import assertk.assertions.containsExactly
import cat.xlagunas.designsystem.theme.VivTheme
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
class VivCallControlBarTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val labels = VivCallControlLabels("Microphone", "Camera", "Flip camera", "Hang up", "On", "Off")
    private val events = mutableListOf<String>()

    private fun setBar(
        micOn: Boolean = true,
        cameraOn: Boolean = true,
    ) {
        composeRule.setContent {
            VivTheme {
                VivCallControlBar(
                    micOn = micOn,
                    cameraOn = cameraOn,
                    onToggleMic = { events += "mic" },
                    onToggleCamera = { events += "camera" },
                    onFlipCamera = { events += "flip" },
                    onHangUp = { events += "hangUp" },
                    labels = labels,
                )
            }
        }
    }

    private fun hasState(
        description: String,
        state: ToggleableState,
    ) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, description)
        .and(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, state))

    @Test
    fun givenBar_whenMicClicked_thenOnlyMicInvokedOnce() {
        setBar()
        composeRule.onNodeWithContentDescription("Microphone").performClick()
        assertThat(events).containsExactly("mic")
    }

    @Test
    fun givenBar_whenCameraClicked_thenOnlyCameraInvokedOnce() {
        setBar()
        composeRule.onNodeWithContentDescription("Camera").performClick()
        assertThat(events).containsExactly("camera")
    }

    @Test
    fun givenBar_whenFlipClicked_thenOnlyFlipInvokedOnce() {
        setBar()
        composeRule.onNodeWithContentDescription("Flip camera").performClick()
        assertThat(events).containsExactly("flip")
    }

    @Test
    fun givenBar_whenHangUpClicked_thenOnlyHangUpInvokedOnce() {
        setBar()
        composeRule.onNodeWithContentDescription("Hang up").performClick()
        assertThat(events).containsExactly("hangUp")
    }

    @Test
    fun givenMicOn_whenShown_thenMicIsOnAndAnnounced() {
        setBar(micOn = true)
        composeRule.onNodeWithContentDescription("Microphone").assert(hasState("On", ToggleableState.On))
    }

    @Test
    fun givenMicOff_whenShown_thenMicIsOffAndAnnounced() {
        setBar(micOn = false)
        composeRule.onNodeWithContentDescription("Microphone").assert(hasState("Off", ToggleableState.Off))
    }

    @Test
    fun givenCameraOn_whenShown_thenCameraIsOnAndAnnounced() {
        setBar(cameraOn = true)
        composeRule.onNodeWithContentDescription("Camera").assert(hasState("On", ToggleableState.On))
    }

    @Test
    fun givenCameraOff_whenShown_thenCameraIsOffAndAnnounced() {
        setBar(cameraOn = false)
        composeRule.onNodeWithContentDescription("Camera").assert(hasState("Off", ToggleableState.Off))
    }
}
