package cat.xlagunas.conference

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import cat.xlagunas.designsystem.theme.VivTheme
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziOptions.CompareOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage

val vivRoborazziOptions =
    RoborazziOptions(
        compareOptions = CompareOptions(changeThreshold = 0.01f),
    )

/**
 * Renders a full screen in [VivTheme] and records or verifies `<name>_light|dark.png`. [interact]
 * runs after the first composition, for example to click a button before capturing.
 */
fun ComposeContentTestRule.captureVivScreenshot(
    name: String,
    darkTheme: Boolean,
    interact: ComposeContentTestRule.() -> Unit = {},
    content: @Composable () -> Unit,
) {
    setContent { VivTheme(darkTheme) { content() } }
    waitForIdle()
    interact()
    waitForIdle()
    captureScreenRoboImage(
        "src/androidHostTest/screenshots/${name}_${if (darkTheme) "dark" else "light"}.png",
        roborazziOptions = vivRoborazziOptions,
    )
}
