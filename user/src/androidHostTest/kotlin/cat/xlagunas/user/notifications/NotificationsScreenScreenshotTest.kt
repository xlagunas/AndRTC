package cat.xlagunas.user.notifications

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import cat.xlagunas.user.captureVivScreenshot
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h900dp")
class NotificationsScreenScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun givenLightTheme_whenShown_thenMatchesBaseline() = capture(darkTheme = false)

    @Test
    fun givenDarkTheme_whenShown_thenMatchesBaseline() = capture(darkTheme = true)

    @Test
    @Config(qualifiers = "w320dp-h480dp")
    fun givenSmallScreenAndLargeFont_whenScrolled_thenBothButtonsReachable() {
        RuntimeEnvironment.setFontScale(2f)

        composeRule.captureVivScreenshot(
            name = "notifications_large_font",
            darkTheme = false,
            interact = {
                onNodeWithTag("notifications_allow_button").performScrollTo().assertIsDisplayed()
                onNodeWithTag("notifications_not_now_button").performScrollTo().assertIsDisplayed()
            },
        ) { NotificationsScreen(onAllow = {}, onNotNow = {}) }
    }

    private fun capture(darkTheme: Boolean) =
        composeRule.captureVivScreenshot("notifications", darkTheme) { NotificationsScreen(onAllow = {}, onNotNow = {}) }
}
