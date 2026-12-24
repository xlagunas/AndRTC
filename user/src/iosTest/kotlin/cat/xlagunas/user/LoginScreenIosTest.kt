package cat.xlagunas.user

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import assertk.assertThat
import assertk.assertions.containsExactly
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.login_title
import cat.xlagunas.user.login.LoginScreen
import cat.xlagunas.user.login.LoginState
import org.jetbrains.compose.resources.getString
import kotlin.test.Test

/** Renders a real screen on iOS, with its texts; its look is covered by the Android screenshots. */
@OptIn(ExperimentalTestApi::class)
class LoginScreenIosTest {
    @Test
    fun givenLoginScreen_whenCredentialsEntered_thenLogsInWithThem() =
        runComposeUiTest {
            val logins = mutableListOf<Pair<String, String>>()
            setContent {
                VivTheme {
                    LoginScreen(
                        state = LoginState.Idle,
                        onLogin = { username, password -> logins += username to password },
                        onCreateAccount = {},
                    )
                }
            }

            onNodeWithText(getString(Res.string.login_title)).assertIsDisplayed()
            onNodeWithTag("login_username").performTextInput("anna")
            onNodeWithTag("login_password").performTextInput("secret")
            onNodeWithTag("login_button").performClick()
            waitForIdle()

            assertThat(logins).containsExactly("anna" to "secret")
        }
}
