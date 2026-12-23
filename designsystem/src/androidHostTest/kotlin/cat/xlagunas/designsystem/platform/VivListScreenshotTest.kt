package cat.xlagunas.designsystem.platform

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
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
class VivListScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun givenLightSystemTheme_whenVivList_thenMatchesBaseline() {
        composeRule.setContent {
            VivTheme {
                Surface {
                    ListContent()
                }
            }
        }
        composeRule.onRoot().captureRoboImage("src/androidHostTest/screenshots/list_light.png", roborazziOptions = vivRoborazziOptions)
    }

    @Test
    @Config(qualifiers = "+night")
    fun givenDarkSystemTheme_whenVivList_thenMatchesBaseline() {
        composeRule.setContent {
            VivTheme {
                Surface {
                    ListContent()
                }
            }
        }
        composeRule.onRoot().captureRoboImage("src/androidHostTest/screenshots/list_dark.png", roborazziOptions = vivRoborazziOptions)
    }
}

@androidx.compose.runtime.Composable
private fun ListContent() {
    androidx.compose.foundation.layout.Column {
        VivListSection(title = "Requests") {
            VivListRow(
                headline = "Ada Lovelace",
                supporting = "Wants to be your contact",
                trailing = { Icon(Icons.Filled.Add, contentDescription = "Accept") },
                onClick = {},
            )
            VivListRow(headline = "Alan Turing")
        }
        VivListSection {
            VivListRow(headline = "Grace Hopper")
        }
    }
}
