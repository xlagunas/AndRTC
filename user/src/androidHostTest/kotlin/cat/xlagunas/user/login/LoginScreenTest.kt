package cat.xlagunas.user.login

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.login_password_required
import cat.xlagunas.resources.login_username_required
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LoginScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val logins = mutableListOf<Pair<String, String>>()
    private var createAccountClicks = 0

    private fun string(resource: StringResource) = runBlocking { getString(resource) }

    private fun show(state: LoginState = LoginState.Idle) {
        composeRule.setContent {
            VivTheme {
                LoginScreen(
                    state = state,
                    onLogin = { user, password -> logins += user to password },
                    onCreateAccount = { createAccountClicks++ },
                )
            }
        }
    }

    @Test
    fun givenEmptyFields_whenLoginClicked_thenShowsInlineErrorsAndDoesNotCallOnLogin() {
        show()

        composeRule.onNodeWithTag("login_button").performClick()

        composeRule.onNodeWithText(string(Res.string.login_username_required)).assertIsDisplayed()
        composeRule.onNodeWithText(string(Res.string.login_password_required)).assertIsDisplayed()
        assertThat(logins).isEmpty()
    }

    @Test
    fun givenFilledFields_whenLoginClicked_thenCallsOnLoginWithValues() {
        show()

        composeRule.onNodeWithTag("login_username").performTextInput("ada")
        composeRule.onNodeWithTag("login_password").performTextInput("secret")
        composeRule.onNodeWithTag("login_button").performClick()

        assertThat(logins).containsExactly("ada" to "secret")
    }

    @Test
    fun givenLoading_thenLoginButtonDisabled() {
        show(LoginState.Loading)

        composeRule.onNodeWithTag("login_button").assertIsNotEnabled()
    }

    @Test
    fun givenIdle_thenLoginButtonEnabled() {
        show()

        composeRule.onNodeWithTag("login_button").assertIsEnabled()
    }

    @Test
    fun whenCreateAccountClicked_thenCallsOnCreateAccount() {
        show()

        composeRule.onNodeWithTag("login_create_account").performScrollTo().performClick()

        assertThat(createAccountClicks).isEqualTo(1)
    }
}
