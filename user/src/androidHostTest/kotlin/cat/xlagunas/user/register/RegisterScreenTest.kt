package cat.xlagunas.user.register

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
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
import cat.xlagunas.resources.register_email_invalid
import cat.xlagunas.resources.register_field_required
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
class RegisterScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val registered = mutableListOf<RegisterForm>()

    private fun string(resource: StringResource) = runBlocking { getString(resource) }

    private fun show(state: RegistrationState = RegistrationState.Idle) {
        composeRule.setContent {
            VivTheme { RegisterScreen(state = state, onRegister = { registered += it }, onBack = {}) }
        }
    }

    private fun type(
        tag: String,
        text: String,
    ) = composeRule.onNodeWithTag(tag).performScrollTo().performTextInput(text)

    private fun clickRegister() = composeRule.onNodeWithTag("register_button").performScrollTo().performClick()

    @Test
    fun givenInvalidForm_whenRegisterClicked_thenInlineErrorsAndNoCallback() {
        show()
        type("register_email", "nope")

        clickRegister()

        composeRule.onNodeWithText(string(Res.string.register_email_invalid)).performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText(string(Res.string.register_field_required)).assertCountEquals(4)
        assertThat(registered).isEmpty()
    }

    @Test
    fun givenValidForm_whenRegisterClicked_thenCallbackWithForm() {
        show()
        type("register_username", "ada")
        type("register_first_name", "Ada")
        type("register_last_name", "Lovelace")
        type("register_email", "ada@example.com")
        type("register_password", "secret")

        clickRegister()

        assertThat(registered).containsExactly(RegisterForm("ada", "Ada", "Lovelace", "ada@example.com", "secret"))
    }

    @Test
    fun givenLoading_thenButtonDisabled() {
        show(RegistrationState.Loading)

        composeRule.onNodeWithTag("register_button").assertIsNotEnabled()
    }

    @Test
    fun givenGoogleBusy_thenRegisterDisabled() {
        composeRule.setContent {
            VivTheme {
                RegisterScreen(state = RegistrationState.Idle, onRegister = {}, onBack = {}, googleBusy = true)
            }
        }

        composeRule.onNodeWithTag("register_button").assertIsNotEnabled()
    }

    private var googleClicks = 0

    private fun showWithGoogle(
        onGoogle: (() -> Unit)? = { googleClicks++ },
        googleEnabled: Boolean = true,
    ) {
        composeRule.setContent {
            VivTheme {
                RegisterScreen(
                    state = RegistrationState.Idle,
                    onRegister = {},
                    onBack = {},
                    onGoogle = onGoogle,
                    googleEnabled = googleEnabled,
                )
            }
        }
    }

    @Test
    fun givenGoogleCallback_whenRegisterScreenShown_thenButtonCallsIt() {
        showWithGoogle()

        composeRule.onNodeWithTag("register_google").performScrollTo().performClick()

        assertThat(googleClicks).isEqualTo(1)
    }

    @Test
    fun givenNoCallback_whenRegisterScreenShown_thenNoGoogleButton() {
        showWithGoogle(onGoogle = null)

        composeRule.onNodeWithTag("register_google").assertDoesNotExist()
    }

    @Test
    fun givenGoogleDisabled_whenShown_thenButtonDisabled() {
        showWithGoogle(googleEnabled = false)

        composeRule.onNodeWithTag("register_google").assertIsNotEnabled()
    }
}
