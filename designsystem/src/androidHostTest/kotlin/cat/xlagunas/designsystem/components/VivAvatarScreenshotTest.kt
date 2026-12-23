package cat.xlagunas.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
class VivAvatarScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun givenLightTheme_whenAvatars_thenMatchesBaseline() {
        composeRule.captureVivScreenshot("avatar", darkTheme = false) { AvatarRows() }
    }

    @Test
    fun givenDarkTheme_whenAvatars_thenMatchesBaseline() {
        composeRule.captureVivScreenshot("avatar", darkTheme = true) { AvatarRows() }
    }

    @Composable
    private fun AvatarRows() {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(28.dp, 36.dp, 96.dp).forEach { size ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    VivAvatar("Ada Lovelace", "ada", size = size)
                    VivAvatar("bob", "bob", size = size)
                    VivAvatar("Zoë Kravitz", "zoe", size = size)
                }
            }
        }
    }
}
