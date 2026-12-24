package cat.xlagunas.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
class VivGoogleButtonScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun givenLightTheme_whenGoogleButton_thenMatchesBaseline() {
        composeRule.captureVivScreenshot("google_button", darkTheme = false) { Buttons() }
    }

    @Test
    fun givenDarkTheme_whenGoogleButton_thenMatchesBaseline() {
        composeRule.captureVivScreenshot("google_button", darkTheme = true) { Buttons() }
    }

    @Composable
    private fun Buttons() {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            VivGoogleButton(text = "Continue with Google", onClick = {}, modifier = Modifier.fillMaxWidth())
            VivGoogleButton(text = "Continue with Google", onClick = {}, modifier = Modifier.fillMaxWidth(), enabled = false)
        }
    }
}
