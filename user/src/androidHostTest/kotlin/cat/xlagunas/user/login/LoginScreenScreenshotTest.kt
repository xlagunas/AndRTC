package cat.xlagunas.user.login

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
class LoginScreenScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun capture(
        name: String,
        darkTheme: Boolean,
        state: LoginState = LoginState.Idle,
        clickLogin: Boolean = false,
        linking: Boolean = false,
    ) = composeRule.captureVivScreenshot(
        name = name,
        darkTheme = darkTheme,
        interact = { if (clickLogin) onNodeWithTag("login_button").performClick() },
    ) {
        LoginScreen(state = state, onLogin = { _, _ -> }, onCreateAccount = {}, linking = linking, onGoogle = {})
    }

    @Test
    fun givenLightTheme_whenLoginIdle_thenMatchesBaseline() = capture("login_idle", darkTheme = false)

    @Test
    fun givenDarkTheme_whenLoginIdle_thenMatchesBaseline() = capture("login_idle", darkTheme = true)

    @Test
    fun givenLightTheme_whenLoginLoading_thenMatchesBaseline() = capture("login_loading", darkTheme = false, state = LoginState.Loading)

    @Test
    fun givenDarkTheme_whenLoginLoading_thenMatchesBaseline() = capture("login_loading", darkTheme = true, state = LoginState.Loading)

    @Test
    fun givenLightTheme_whenLoginWithFieldErrors_thenMatchesBaseline() = capture("login_errors", darkTheme = false, clickLogin = true)

    @Test
    fun givenDarkTheme_whenLoginWithFieldErrors_thenMatchesBaseline() = capture("login_errors", darkTheme = true, clickLogin = true)

    @Test
    fun givenLightTheme_whenLoginLinking_thenMatchesBaseline() = capture("login_linking", darkTheme = false, linking = true)

    @Test
    fun givenDarkTheme_whenLoginLinking_thenMatchesBaseline() = capture("login_linking", darkTheme = true, linking = true)
}
