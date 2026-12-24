package cat.xlagunas.designsystem.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import assertk.assertThat
import assertk.assertions.isEqualTo
import cat.xlagunas.designsystem.theme.VivTheme
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
class VivContactRowTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun givenContactRow_whenCallClicked_thenOnCallClickInvokedOnce() {
        var calls = 0
        composeRule.setContent {
            VivTheme { VivContactRow("Ada", "ada", onCallClick = { calls++ }, callContentDescription = "Call Ada") }
        }
        composeRule.onNodeWithContentDescription("Call Ada").performClick()
        assertThat(calls).isEqualTo(1)
    }

    @Test
    fun givenPendingRow_whenShown_thenShowsPendingTextAndNoCallButton() {
        composeRule.setContent {
            VivTheme {
                VivContactRow(
                    "Ada",
                    "ada",
                    onCallClick = {},
                    callContentDescription = "Call Ada",
                    pending = true,
                    pendingText = "Waiting for reply",
                )
            }
        }
        composeRule.onNodeWithText("Waiting for reply").assertIsDisplayed()
        composeRule.onAllNodesWithContentDescription("Call Ada").assertCountEquals(0)
        composeRule.onAllNodesWithText("@ada").assertCountEquals(0)
    }

    @Test
    fun givenNotPending_whenShown_thenShowsUsername() {
        composeRule.setContent {
            VivTheme { VivContactRow("Ada", "ada", onCallClick = {}, callContentDescription = "Call Ada") }
        }
        composeRule.onNodeWithText("@ada").assertIsDisplayed()
    }

    @Test
    fun givenCallButtonModifier_whenTaggedButtonClicked_thenOnCallClick() {
        var calls = 0
        composeRule.setContent {
            VivTheme {
                VivContactRow(
                    "Ada",
                    "ada",
                    onCallClick = { calls++ },
                    callContentDescription = "Call Ada",
                    callButtonModifier = Modifier.testTag("call"),
                )
            }
        }
        composeRule.onNodeWithTag("call").performClick()
        assertThat(calls).isEqualTo(1)
    }
}
