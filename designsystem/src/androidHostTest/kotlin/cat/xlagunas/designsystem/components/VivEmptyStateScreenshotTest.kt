package cat.xlagunas.designsystem.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import cat.xlagunas.designsystem.captureVivScreenshot
import cat.xlagunas.designsystem.icons.VivIcons
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h900dp")
class VivEmptyStateScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun givenLightTheme_whenEmptyState_thenMatchesBaseline() {
        composeRule.captureVivScreenshot("empty_state", darkTheme = false) { Content() }
    }

    @Test
    fun givenDarkTheme_whenEmptyState_thenMatchesBaseline() {
        composeRule.captureVivScreenshot("empty_state", darkTheme = true) { Content() }
    }

    @Composable
    private fun Content() {
        VivEmptyState(
            icon = VivIcons.PersonAdd,
            title = "No contacts yet",
            message = "Add someone by name or username to start calling.",
            actionText = "Add a contact",
            onAction = {},
        )
    }
}
