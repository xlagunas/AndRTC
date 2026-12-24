package cat.xlagunas.designsystem.platform

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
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
class VivAddContactEntryScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun givenLightSystemTheme_whenVivAddContactEntry_thenMatchesBaseline() {
        composeRule.setContent {
            VivTheme {
                Surface {
                    Box(
                        Modifier.padding(16.dp),
                    ) { VivAddContactEntry(text = "Add contact", onClick = {}) }
                }
            }
        }
        composeRule.onRoot().captureRoboImage(
            "src/androidHostTest/screenshots/add_contact_entry_light.png",
            roborazziOptions = vivRoborazziOptions,
        )
    }

    @Test
    @Config(qualifiers = "+night")
    fun givenDarkSystemTheme_whenVivAddContactEntry_thenMatchesBaseline() {
        composeRule.setContent {
            VivTheme {
                Surface {
                    Box(
                        Modifier.padding(16.dp),
                    ) { VivAddContactEntry(text = "Add contact", onClick = {}) }
                }
            }
        }
        composeRule.onRoot().captureRoboImage(
            "src/androidHostTest/screenshots/add_contact_entry_dark.png",
            roborazziOptions = vivRoborazziOptions,
        )
    }
}
