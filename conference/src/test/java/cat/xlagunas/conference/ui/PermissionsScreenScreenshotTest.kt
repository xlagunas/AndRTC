package cat.xlagunas.conference.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import cat.xlagunas.conference.ComponentActivityRegistrationRule
import cat.xlagunas.conference.captureVivScreenshot
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h900dp")
class PermissionsScreenScreenshotTest {
    private val composeRule = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(ComponentActivityRegistrationRule()).around(composeRule)

    private fun capture(
        name: String,
        darkTheme: Boolean,
        body: String,
        primaryText: String,
    ) {
        // Robolectric cannot read this dynamic feature's resources, so the copy is passed in.
        composeRule.captureVivScreenshot(name = name, darkTheme = darkTheme) {
            PermissionsScreenContent(
                title = "Camera and microphone",
                body = body,
                allowText = primaryText,
                notNowText = "Not now",
                onAllowAccess = {},
                onNotNow = {},
            )
        }
        composeRule.onNodeWithText(primaryText).assertExists()
        composeRule.onNodeWithTag("permissions_not_now_button").assertExists()
    }

    @Test
    fun givenLightTheme_whenExplainMode_thenMatchesBaseline() =
        capture("permissions_explain", darkTheme = false, body = EXPLAIN, primaryText = "Allow access")

    @Test
    fun givenDarkTheme_whenExplainMode_thenMatchesBaseline() =
        capture("permissions_explain", darkTheme = true, body = EXPLAIN, primaryText = "Allow access")

    @Test
    fun givenLightTheme_whenSettingsMode_thenMatchesBaseline() =
        capture("permissions_settings", darkTheme = false, body = SETTINGS_EXPLAIN, primaryText = "Open settings")

    @Test
    fun givenDarkTheme_whenSettingsMode_thenMatchesBaseline() =
        capture("permissions_settings", darkTheme = true, body = SETTINGS_EXPLAIN, primaryText = "Open settings")

    private companion object {
        const val EXPLAIN = "Viv needs your camera and microphone so the people you call can see and hear you."
        const val SETTINGS_EXPLAIN = "Camera or microphone access is turned off. Open settings and allow access for Viv."
    }
}
