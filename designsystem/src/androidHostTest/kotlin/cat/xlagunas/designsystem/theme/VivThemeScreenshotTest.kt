package cat.xlagunas.designsystem.theme

import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import cat.xlagunas.designsystem.vivRoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h900dp")
class VivThemeScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun givenLightSystemTheme_whenThemeSwatch_thenMatchesBaseline() {
        composeRule.setContent { VivTheme { Surface { ThemeSwatch() } } }
        composeRule.onRoot().captureRoboImage(
            "src/androidHostTest/screenshots/theme_swatch_light.png",
            roborazziOptions = vivRoborazziOptions,
        )
    }

    @Test
    @Config(qualifiers = "+night")
    fun givenDarkSystemTheme_whenThemeSwatch_thenMatchesBaseline() {
        composeRule.setContent { VivTheme { Surface { ThemeSwatch() } } }
        composeRule.onRoot().captureRoboImage(
            "src/androidHostTest/screenshots/theme_swatch_dark.png",
            roborazziOptions = vivRoborazziOptions,
        )
    }
}
