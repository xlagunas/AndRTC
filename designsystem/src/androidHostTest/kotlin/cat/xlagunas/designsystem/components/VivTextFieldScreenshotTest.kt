package cat.xlagunas.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
class VivTextFieldScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun givenLightTheme_whenTextFields_thenMatchesBaseline() {
        composeRule.captureVivScreenshot("text_field", darkTheme = false) { Fields() }
    }

    @Test
    fun givenDarkTheme_whenTextFields_thenMatchesBaseline() {
        composeRule.captureVivScreenshot("text_field", darkTheme = true) { Fields() }
    }

    @Composable
    private fun Fields() {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            VivTextField("", {}, label = "Username", modifier = Modifier.fillMaxWidth())
            VivTextField("ada@viv.app", {}, label = "Email", modifier = Modifier.fillMaxWidth())
            VivTextField("ada", {}, label = "Username", error = "Username is taken", modifier = Modifier.fillMaxWidth())
            VivTextField("secret", {}, label = "Password", isPassword = true, modifier = Modifier.fillMaxWidth())
        }
    }
}
