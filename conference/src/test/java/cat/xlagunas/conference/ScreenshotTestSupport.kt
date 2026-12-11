package cat.xlagunas.conference

import android.content.pm.ActivityInfo
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import cat.xlagunas.designsystem.theme.VivTheme
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziOptions.CompareOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.rules.ExternalResource
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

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
        "src/test/screenshots/${name}_${if (darkTheme) "dark" else "light"}.png",
        roborazziOptions = vivRoborazziOptions,
    )
}

/**
 * Registers [ComponentActivity] (without an action bar) with Robolectric's package manager. `conference` is a dynamic
 * feature, so its tests cannot use `includeAndroidResources` (Robolectric rejects the split APK)
 * and the merged test manifest that declares the activity is not loaded. Put it outside the
 * compose rule in a [org.junit.rules.RuleChain].
 */
class ComponentActivityRegistrationRule : ExternalResource() {
    override fun before() {
        val application = RuntimeEnvironment.getApplication()
        val activity =
            ActivityInfo().apply {
                name = ComponentActivity::class.java.name
                packageName = application.packageName
                // No action bar (as in the ui-test-manifest theme), so it stays out of the baselines.
                theme = android.R.style.Theme_Material_Light_NoActionBar
            }
        shadowOf(application.packageManager).addOrUpdateActivity(activity)
    }
}
