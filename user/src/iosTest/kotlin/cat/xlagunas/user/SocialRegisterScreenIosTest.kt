package cat.xlagunas.user

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import assertk.assertThat
import assertk.assertions.containsExactly
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.social_register_title
import cat.xlagunas.resources.social_signed_in_as
import cat.xlagunas.user.social.SocialLoginState
import cat.xlagunas.user.social.SocialRegisterForm
import cat.xlagunas.user.social.SocialRegisterScreen
import cat.xlagunas.user.social.SocialRegisterUiState
import cat.xlagunas.user.social.SocialSuggestion
import org.jetbrains.compose.resources.getString
import kotlin.test.Test

/** Renders a real screen on iOS, with its texts; its look is covered by the Android screenshots. */
@OptIn(ExperimentalTestApi::class)
class SocialRegisterScreenIosTest {
    @Test
    fun givenSuggestion_whenCreateAccount_thenRegistersIt() =
        runComposeUiTest {
            val registrations = mutableListOf<SocialRegisterForm>()
            setContent {
                VivTheme {
                    SocialRegisterScreen(
                        state =
                            SocialRegisterUiState(
                                suggestion = SocialSuggestion("anna", "Anna", "Puig", "anna@example.com", null),
                                proposedUsername = null,
                                step = SocialLoginState.Idle,
                                accountChanged = false,
                            ),
                        onRegister = { registrations += it },
                        onHaveAccount = {},
                        onBack = {},
                    )
                }
            }

            onNodeWithText(getString(Res.string.social_register_title)).assertIsDisplayed()
            onNodeWithText(getString(Res.string.social_signed_in_as, "anna@example.com")).assertIsDisplayed()
            onNodeWithTag("social_create").performScrollTo().performClick()
            waitForIdle()

            assertThat(registrations).containsExactly(SocialRegisterForm("anna", "Anna", "Puig"))
        }
}
