package cat.xlagunas.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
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
class VivRequestCardScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun givenLightTheme_whenRequestCard_thenMatchesBaseline() {
        composeRule.captureVivScreenshot("request_card", darkTheme = false) { Content() }
    }

    @Test
    fun givenDarkTheme_whenRequestCard_thenMatchesBaseline() {
        composeRule.captureVivScreenshot("request_card", darkTheme = true) { Content() }
    }

    @Composable
    private fun Content() {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            VivRequestCard("Alan Turing", "alan", "Accept", {}, {}, "Reject request")
            VivRequestCard(
                "Alexander Maximilian von Hohenzollern-Sigmaringen the Third",
                "averyveryverylongusername",
                "Accept",
                {},
                {},
                "Reject request",
            )
        }
    }
}
