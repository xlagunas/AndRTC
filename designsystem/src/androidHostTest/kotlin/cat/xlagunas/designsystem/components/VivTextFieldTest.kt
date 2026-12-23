package cat.xlagunas.designsystem.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEqualTo
import cat.xlagunas.designsystem.theme.VivTheme
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
class VivTextFieldTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val hasErrorSemantics = SemanticsMatcher.keyIsDefined(SemanticsProperties.Error)

    @Test
    fun givenError_whenTextField_thenShowsErrorTextAndErrorSemantics() {
        composeRule.setContent {
            VivTheme { VivTextField("ada", {}, label = "Username", error = "Username is taken") }
        }
        composeRule.onNodeWithText("Username is taken").assertIsDisplayed()
        composeRule.onAllNodes(hasErrorSemantics).assertCountEquals(1)
        val announced =
            composeRule
                .onNode(hasErrorSemantics)
                .fetchSemanticsNode()
                .config[SemanticsProperties.Error]
        assertThat(announced).isEqualTo("Username is taken")
    }

    @Test
    fun givenNoError_whenTextField_thenNoErrorSemanticsAndNoSupportingText() {
        composeRule.setContent {
            VivTheme { VivTextField("ada", {}, label = "Username", error = null) }
        }
        composeRule.onAllNodes(hasErrorSemantics).assertCountEquals(0)
        composeRule.onAllNodesWithText("Username is taken").assertCountEquals(0)
    }

    @Test
    fun givenField_whenTyping_thenOnValueChangeReceivesText() {
        var captured = ""
        composeRule.setContent {
            VivTheme {
                var value by remember { mutableStateOf("") }
                VivTextField(
                    value = value,
                    onValueChange = {
                        value = it
                        captured = it
                    },
                    label = "Username",
                )
            }
        }
        composeRule.onNode(hasSetTextAction()).performTextInput("ab")
        assertThat(captured).isEqualTo("ab")
    }

    @Test
    fun givenPassword_whenTextField_thenValueIsMasked() {
        composeRule.setContent {
            VivTheme { VivTextField("secret", {}, label = "Password", isPassword = true) }
        }
        // InputText keeps the raw value for tests; EditableText is what is displayed.
        val shown =
            composeRule
                .onNode(hasSetTextAction())
                .fetchSemanticsNode()
                .config[SemanticsProperties.EditableText]
                .text
        assertThat(shown).isNotEqualTo("secret")
        assertThat(shown.length).isEqualTo("secret".length)
    }
}
