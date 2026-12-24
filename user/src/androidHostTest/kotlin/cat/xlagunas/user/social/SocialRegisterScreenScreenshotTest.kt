package cat.xlagunas.user.social

import androidx.compose.ui.test.junit4.createComposeRule
import cat.xlagunas.user.captureVivScreenshot
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h900dp")
class SocialRegisterScreenScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun capture(
        name: String,
        darkTheme: Boolean,
        proposedUsername: String? = null,
        step: SocialLoginState = SocialLoginState.Idle,
    ) = composeRule.captureVivScreenshot(name = name, darkTheme = darkTheme) {
        SocialRegisterScreen(
            state =
                SocialRegisterUiState(
                    suggestion = SocialSuggestion("anna", "Anna", "Puig", "anna@example.com", null),
                    proposedUsername = proposedUsername,
                    step = step,
                    accountChanged = false,
                ),
            onRegister = {},
            onHaveAccount = {},
            onBack = {},
        )
    }

    @Test
    fun givenLightTheme_whenPrefilled_thenMatchesBaseline() = capture("social_register_prefilled", darkTheme = false)

    @Test
    fun givenDarkTheme_whenPrefilled_thenMatchesBaseline() = capture("social_register_prefilled", darkTheme = true)

    @Test
    fun givenLightTheme_whenUsernameTaken_thenMatchesBaseline() =
        capture("social_register_username_taken", darkTheme = false, proposedUsername = "anna482")

    @Test
    fun givenDarkTheme_whenUsernameTaken_thenMatchesBaseline() =
        capture("social_register_username_taken", darkTheme = true, proposedUsername = "anna482")

    @Test
    fun givenLightTheme_whenWorking_thenMatchesBaseline() =
        capture("social_register_working", darkTheme = false, step = SocialLoginState.Working)

    @Test
    fun givenDarkTheme_whenWorking_thenMatchesBaseline() =
        capture("social_register_working", darkTheme = true, step = SocialLoginState.Working)
}
