package cat.xlagunas.designsystem.platform

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.designsystem.vivRoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h900dp")
class VivSheetScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun givenLightSystemTheme_whenVivSheet_thenMatchesBaseline() {
        composeRule.setContent {
            VivTheme {
                Surface(Modifier.fillMaxSize()) {
                    SheetContent()
                }
            }
        }
        composeRule.waitForIdle()
        captureScreenRoboImage("src/androidHostTest/screenshots/sheet_light.png", roborazziOptions = vivRoborazziOptions)
    }

    @Test
    @Config(qualifiers = "+night")
    fun givenDarkSystemTheme_whenVivSheet_thenMatchesBaseline() {
        composeRule.setContent {
            VivTheme {
                Surface(Modifier.fillMaxSize()) {
                    SheetContent()
                }
            }
        }
        composeRule.waitForIdle()
        captureScreenRoboImage("src/androidHostTest/screenshots/sheet_dark.png", roborazziOptions = vivRoborazziOptions)
    }
}

@androidx.compose.runtime.Composable
private fun SheetContent() {
    VivSheet(onDismissRequest = {}, title = "Add contact") {
        Text(text = "Enter the username of the person you want to add.")
    }
}
