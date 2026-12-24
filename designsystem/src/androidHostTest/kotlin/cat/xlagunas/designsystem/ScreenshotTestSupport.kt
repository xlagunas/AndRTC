package cat.xlagunas.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.unit.dp
import cat.xlagunas.designsystem.theme.VivTheme
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziOptions.CompareOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage

val vivRoborazziOptions =
    RoborazziOptions(
        compareOptions = CompareOptions(changeThreshold = 0.01f),
    )

/** Renders [content] in [VivTheme] on a padded surface and records or verifies `<name>_light|dark.png`. */
fun ComposeContentTestRule.captureVivScreenshot(
    name: String,
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    setContent {
        VivTheme(darkTheme) {
            Surface(Modifier.fillMaxSize()) {
                Box(Modifier.padding(16.dp)) { content() }
            }
        }
    }
    waitForIdle()
    captureScreenRoboImage(
        "src/androidHostTest/screenshots/${name}_${if (darkTheme) "dark" else "light"}.png",
        roborazziOptions = vivRoborazziOptions,
    )
}
