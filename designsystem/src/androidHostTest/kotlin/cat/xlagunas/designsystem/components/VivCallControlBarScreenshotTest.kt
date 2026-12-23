package cat.xlagunas.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import cat.xlagunas.designsystem.captureVivScreenshot
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h900dp")
class VivCallControlBarScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun givenLightTheme_whenCallControlBar_thenMatchesBaseline() {
        composeRule.captureVivScreenshot("call_control_bar", darkTheme = false) { Content() }
    }

    @Test
    fun givenDarkTheme_whenCallControlBar_thenMatchesBaseline() {
        composeRule.captureVivScreenshot("call_control_bar", darkTheme = true) { Content() }
    }

    @Composable
    private fun Content() {
        val labels = VivCallControlLabels("Microphone", "Camera", "Flip camera", "Hang up", "On", "Off")
        Box(Modifier.background(Color(0xFF2A2A2A)).padding(16.dp)) {
            Column {
                VivCallControlBar(true, true, {}, {}, {}, {}, labels)
                Box(Modifier.padding(top = 16.dp)) {
                    VivCallControlBar(false, false, {}, {}, {}, {}, labels)
                }
            }
        }
    }
}
