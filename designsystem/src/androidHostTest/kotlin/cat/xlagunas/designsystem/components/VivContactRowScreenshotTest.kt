package cat.xlagunas.designsystem.components

import androidx.compose.foundation.layout.Column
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
class VivContactRowScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun givenLightTheme_whenContactRows_thenMatchesBaseline() {
        composeRule.captureVivScreenshot("contact_row", darkTheme = false) { Content() }
    }

    @Test
    fun givenDarkTheme_whenContactRows_thenMatchesBaseline() {
        composeRule.captureVivScreenshot("contact_row", darkTheme = true) { Content() }
    }

    @Composable
    private fun Content() {
        Column {
            VivContactRow("Ada Lovelace", "ada", {}, "Call Ada Lovelace")
            VivContactRow("Grace Hopper", "grace", {}, "Call Grace Hopper", pending = true, pendingText = "Waiting for reply")
            VivContactRow(
                "Abcdefghi Abcdefghi Abcdefghi Abcdefghi Abcdefghi Abcdefghi",
                "averyveryverylongusername",
                {},
                "Call long name",
            )
        }
    }
}
