package cat.xlagunas.designsystem.icons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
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
class VivIconsScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun givenLightTheme_whenIconGrid_thenMatchesBaseline() {
        composeRule.captureVivScreenshot("icons", darkTheme = false) { IconGrid() }
    }

    @Test
    fun givenDarkTheme_whenIconGrid_thenMatchesBaseline() {
        composeRule.captureVivScreenshot("icons", darkTheme = true) { IconGrid() }
    }

    @Composable
    private fun IconGrid() {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(
                VivIcons.Videocam,
                VivIcons.VideocamOff,
                VivIcons.Mic,
                VivIcons.MicOff,
                VivIcons.FlipCamera,
                VivIcons.CallEnd,
                VivIcons.Close,
                VivIcons.PersonAdd,
                VivIcons.ArrowBack,
                VivIcons.Search,
                VivIcons.Notifications,
            ).forEach { Icon(it, contentDescription = null, modifier = Modifier.size(24.dp)) }
        }
    }
}
