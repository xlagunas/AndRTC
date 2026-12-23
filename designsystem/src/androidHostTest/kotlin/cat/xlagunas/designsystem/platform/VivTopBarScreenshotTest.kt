package cat.xlagunas.designsystem.platform

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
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
class VivTopBarScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun givenLightSystemTheme_whenVivTopBar_thenMatchesBaseline() {
        composeRule.setContent {
            VivTheme {
                Surface {
                    VivTopBar(
                        title = "Contacts",
                        navigationIcon = {
                            IconButton(onClick = {}) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                        },
                        actions = {
                            IconButton(onClick = {}) { Icon(Icons.Filled.Add, contentDescription = "Add") }
                        },
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage("src/androidHostTest/screenshots/top_bar_light.png", roborazziOptions = vivRoborazziOptions)
    }

    @Test
    @Config(qualifiers = "+night")
    fun givenDarkSystemTheme_whenVivTopBar_thenMatchesBaseline() {
        composeRule.setContent {
            VivTheme {
                Surface {
                    VivTopBar(
                        title = "Contacts",
                        navigationIcon = {
                            IconButton(onClick = {}) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                        },
                        actions = {
                            IconButton(onClick = {}) { Icon(Icons.Filled.Add, contentDescription = "Add") }
                        },
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage("src/androidHostTest/screenshots/top_bar_dark.png", roborazziOptions = vivRoborazziOptions)
    }
}
