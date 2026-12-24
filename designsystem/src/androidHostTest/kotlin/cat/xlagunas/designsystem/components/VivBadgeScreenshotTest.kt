package cat.xlagunas.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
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
class VivBadgeScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun givenLightTheme_whenBadges_thenMatchesBaseline() {
        composeRule.captureVivScreenshot("badge", darkTheme = false) { Badges() }
    }

    @Test
    fun givenDarkTheme_whenBadges_thenMatchesBaseline() {
        composeRule.captureVivScreenshot("badge", darkTheme = true) { Badges() }
    }

    @Composable
    private fun Badges() {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            VivBadge(1)
            VivBadge(12)
            VivBadge(150)
        }
    }
}
