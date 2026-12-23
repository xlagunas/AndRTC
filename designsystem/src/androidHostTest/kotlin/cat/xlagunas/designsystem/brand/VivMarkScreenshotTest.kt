package cat.xlagunas.designsystem.brand

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import cat.xlagunas.designsystem.theme.VivTheme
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
class VivMarkScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun givenLightSystemTheme_whenVivMark_thenMatchesBaseline() {
        composeRule.setContent { VivTheme { Surface { Mark() } } }
        composeRule.onRoot().captureRoboImage("src/androidHostTest/screenshots/viv_mark_light.png", roborazziOptions = vivRoborazziOptions)
    }

    @Test
    @Config(qualifiers = "+night")
    fun givenDarkSystemTheme_whenVivMark_thenMatchesBaseline() {
        composeRule.setContent { VivTheme { Surface { Mark() } } }
        composeRule.onRoot().captureRoboImage("src/androidHostTest/screenshots/viv_mark_dark.png", roborazziOptions = vivRoborazziOptions)
    }

    @androidx.compose.runtime.Composable
    private fun Mark() {
        VivMark(Modifier.size(120.dp), color = MaterialTheme.colorScheme.onBackground)
    }
}
