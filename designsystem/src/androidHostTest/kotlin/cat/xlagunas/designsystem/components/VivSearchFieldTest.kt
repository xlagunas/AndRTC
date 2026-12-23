package cat.xlagunas.designsystem.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import cat.xlagunas.designsystem.theme.VivTheme
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VivSearchFieldTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val changes = mutableListOf<String>()
    private var searches = 0

    @Test
    fun givenEmptyValue_whenShown_thenPlaceholderAndNoClearButton() {
        show(initial = "")
        composeRule.onNodeWithText("Search contacts").assertExists()
        composeRule.onNodeWithContentDescription("Clear search").assertDoesNotExist()
    }

    @Test
    fun givenValue_whenClearClicked_thenOnValueChangeReceivesEmpty() {
        composeRule.setContent {
            VivTheme {
                VivSearchField(
                    value = "jor",
                    onValueChange = { changes += it },
                    placeholder = "Search contacts",
                    clearContentDescription = "Clear search",
                )
            }
        }
        composeRule.onNodeWithContentDescription("Clear search").performClick()
        assertThat(changes).containsExactly("")
    }

    @Test
    fun givenField_whenTyping_thenOnValueChangeReceivesText() {
        show(initial = "")
        composeRule.onNodeWithTag(TAG).performTextInput("ma")
        assertThat(changes.last()).isEqualTo("ma")
    }

    @Test
    fun givenOnSearch_whenImeActionPerformed_thenOnSearchCalled() {
        show(initial = "", onSearch = { searches++ })
        composeRule.onNodeWithTag(TAG).performImeAction()
        assertThat(searches).isEqualTo(1)
    }

    private fun show(
        initial: String,
        onSearch: (() -> Unit)? = null,
    ) {
        composeRule.setContent {
            VivTheme {
                var value by remember { mutableStateOf(initial) }
                VivSearchField(
                    value = value,
                    onValueChange = {
                        value = it
                        changes += it
                    },
                    placeholder = "Search contacts",
                    clearContentDescription = "Clear search",
                    modifier = Modifier.testTag(TAG),
                    onSearch = onSearch,
                )
            }
        }
    }

    private companion object {
        const val TAG = "search"
    }
}
