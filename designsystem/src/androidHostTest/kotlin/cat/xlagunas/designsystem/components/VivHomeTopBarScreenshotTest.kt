package cat.xlagunas.designsystem.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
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
class VivHomeTopBarScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun givenLightTheme_whenHomeTopBar_thenMatchesBaseline() {
        composeRule.captureVivScreenshot("home_top_bar", darkTheme = false) { Content() }
    }

    @Test
    fun givenDarkTheme_whenHomeTopBar_thenMatchesBaseline() {
        composeRule.captureVivScreenshot("home_top_bar", darkTheme = true) { Content() }
    }

    @Composable
    private fun Content() {
        VivHomeTopBar("Viv", "Xavi Lagunas", "xlagunas", {}, "Open profile")
    }
}
