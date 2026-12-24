package cat.xlagunas.user.social

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.register_field_required
import cat.xlagunas.resources.social_account_changed
import cat.xlagunas.resources.social_signed_in_as
import cat.xlagunas.test.utils.RecordingPictureLoader
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h900dp")
class SocialRegisterScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val registrations = mutableListOf<SocialRegisterForm>()
    private var haveAccountClicks = 0
    private var backClicks = 0

    private val suggestion = SocialSuggestion("anna", "Anna", "Puig", "anna@example.com", null)

    private var state by mutableStateOf(uiState())

    private fun uiState(
        suggestion: SocialSuggestion? = this.suggestion,
        proposedUsername: String? = null,
        step: SocialLoginState = SocialLoginState.Idle,
        accountChanged: Boolean = false,
    ) = SocialRegisterUiState(suggestion, proposedUsername, step, accountChanged)

    private fun string(
        resource: StringResource,
        vararg args: Any,
    ) = runBlocking { getString(resource, *args) }

    private fun show() {
        composeRule.setContent {
            VivTheme {
                SocialRegisterScreen(
                    state = state,
                    onRegister = { registrations += it },
                    onHaveAccount = { haveAccountClicks++ },
                    onBack = { backClicks++ },
                )
            }
        }
    }

    private fun create() = composeRule.onNodeWithTag("social_create").performScrollTo().performClick()

    @Test
    fun givenSuggestion_whenShown_thenFieldsPrefilledAndEmailNotEditable() {
        show()

        composeRule.onNodeWithTag("social_username").assertTextContains("anna")
        composeRule.onNodeWithTag("social_first_name").assertTextContains("Anna")
        composeRule.onNodeWithTag("social_last_name").assertTextContains("Puig")
        composeRule
            .onNodeWithText(string(Res.string.social_signed_in_as, "anna@example.com"))
            .assertIsDisplayed()
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.SetText))
    }

    @Test
    fun givenEmptyUsernameOrFirstName_whenCreate_thenInlineErrorAndNoCall() {
        show()

        composeRule.onNodeWithTag("social_username").performTextClearance()
        create()
        composeRule.onNodeWithText(string(Res.string.register_field_required)).assertExists()

        composeRule.onNodeWithTag("social_username").performTextInput("anna")
        composeRule.onNodeWithTag("social_first_name").performTextReplacement("  ")
        create()
        composeRule.onNodeWithText(string(Res.string.register_field_required)).assertExists()

        assertThat(registrations).isEmpty()
    }

    @Test
    fun givenEmptyLastName_whenCreate_thenRegisters() {
        show()

        composeRule.onNodeWithTag("social_last_name").performTextClearance()
        create()

        assertThat(registrations).containsExactly(SocialRegisterForm("anna", "Anna", ""))
    }

    @Test
    fun givenProposedUsername_whenTapped_thenFieldFilled() {
        state = uiState(proposedUsername = "anna482")
        show()

        composeRule.onNodeWithTag("social_proposed_username").performClick()

        composeRule.onNodeWithTag("social_username").assertTextContains("anna482")
        composeRule.onNodeWithTag("social_proposed_username").assertDoesNotExist()
    }

    @Test
    fun givenTypedFields_whenOnlyStepAndProposalChange_thenTextKept() {
        show()
        composeRule.onNodeWithTag("social_username").performTextReplacement("annap")

        state = uiState(step = SocialLoginState.Working)
        composeRule.waitForIdle()
        state = uiState(proposedUsername = "anna482")

        composeRule.onNodeWithTag("social_username").assertTextContains("annap")
    }

    @Test
    fun givenTypedFields_whenAccountChanges_thenNewDetailsAndNoticeShown() {
        show()
        composeRule.onNodeWithTag("social_username").performTextReplacement("annap")

        state = uiState(SocialSuggestion("bob", "Bob", "", "bob@example.com", null), accountChanged = true)

        composeRule.onNodeWithTag("social_username").assertTextContains("bob")
        composeRule.onNodeWithText(string(Res.string.social_signed_in_as, "bob@example.com")).assertIsDisplayed()
        composeRule.onNodeWithText(string(Res.string.social_account_changed)).assertIsDisplayed()
    }

    @Test
    fun givenWorking_thenCreateDisabled() {
        state = uiState(step = SocialLoginState.Working)
        show()

        composeRule.onNodeWithTag("social_create").assertIsNotEnabled()
    }

    @Test
    fun whenHaveAccountClicked_thenCallsOnHaveAccount() {
        show()

        composeRule.onNodeWithTag("social_have_account").performScrollTo().performClick()

        assertThat(haveAccountClicks).isEqualTo(1)
    }

    @Test
    fun whenBackClicked_thenCallsOnBack() {
        show()

        composeRule.onNodeWithTag("social_back").performClick()

        assertThat(backClicks).isEqualTo(1)
    }

    @Test
    fun givenSuggestionWithPicture_whenShown_thenAsksForIt() {
        RecordingPictureLoader(RuntimeEnvironment.getApplication()).use { pictures ->
            state = uiState(SocialSuggestion("anna", "Anna", "Puig", "anna@example.com", "https://example.com/anna.png"))
            show()
            composeRule.waitForIdle()

            assertThat(pictures.requested).containsExactly("https://example.com/anna.png")
        }
    }

    @Test
    fun givenNothingPending_whenShown_thenNoForm() {
        state = uiState(suggestion = null)
        show()

        composeRule.onNodeWithTag("social_create").assertDoesNotExist()
    }
}
