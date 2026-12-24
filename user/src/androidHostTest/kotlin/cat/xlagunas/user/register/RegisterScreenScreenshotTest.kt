package cat.xlagunas.user.register

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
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
class RegisterScreenScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun capture(
        name: String,
        darkTheme: Boolean,
        state: RegistrationState = RegistrationState.Idle,
        clickRegister: Boolean = false,
    ) = composeRule.captureVivScreenshot(
        name = name,
        darkTheme = darkTheme,
        interact = { if (clickRegister) onNodeWithTag("register_button").performClick() },
    ) {
        RegisterScreen(state = state, onRegister = {}, onBack = {}, onGoogle = {})
    }

    @Test
    fun givenLightTheme_whenRegisterEmpty_thenMatchesBaseline() = capture("register_empty", darkTheme = false)

    @Test
    fun givenDarkTheme_whenRegisterEmpty_thenMatchesBaseline() = capture("register_empty", darkTheme = true)

    @Test
    fun givenLightTheme_whenRegisterWithFieldErrors_thenMatchesBaseline() =
        capture(
            "register_errors",
            darkTheme = false,
            clickRegister = true,
        )

    @Test
    fun givenDarkTheme_whenRegisterWithFieldErrors_thenMatchesBaseline() =
        capture(
            "register_errors",
            darkTheme = true,
            clickRegister = true,
        )

    @Test
    fun givenLightTheme_whenRegisterLoading_thenMatchesBaseline() =
        capture(
            "register_loading",
            darkTheme = false,
            state = RegistrationState.Loading,
        )

    @Test
    fun givenDarkTheme_whenRegisterLoading_thenMatchesBaseline() =
        capture(
            "register_loading",
            darkTheme = true,
            state = RegistrationState.Loading,
        )
}
