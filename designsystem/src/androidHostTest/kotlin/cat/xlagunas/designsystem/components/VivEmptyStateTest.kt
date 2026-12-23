package cat.xlagunas.designsystem.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import assertk.assertThat
import assertk.assertions.isEqualTo
import cat.xlagunas.designsystem.icons.VivIcons
import cat.xlagunas.designsystem.theme.VivTheme
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
class VivEmptyStateTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun givenEmptyState_whenShown_thenShowsTitleAndMessage() {
        composeRule.setContent { VivTheme { VivEmptyState(VivIcons.PersonAdd, "No contacts yet", "Add someone.") } }
        composeRule.onNodeWithText("No contacts yet").assertIsDisplayed()
        composeRule.onNodeWithText("Add someone.").assertIsDisplayed()
    }

    @Test
    fun givenAction_whenActionClicked_thenOnActionInvokedOnce() {
        var calls = 0
        composeRule.setContent {
            VivTheme {
                VivEmptyState(
                    VivIcons.PersonAdd,
                    "No contacts yet",
                    "Add someone.",
                    actionText = "Add a contact",
                    onAction = { calls++ },
                )
            }
        }
        composeRule.onNodeWithText("Add a contact").performClick()
        assertThat(calls).isEqualTo(1)
    }

    @Test
    fun givenNoActionText_whenShown_thenNoButton() {
        composeRule.setContent { VivTheme { VivEmptyState(VivIcons.PersonAdd, "No contacts yet", "Add someone.") } }
        composeRule.onAllNodes(hasClickAction()).assertCountEquals(0)
    }

    @Test
    fun givenActionButtonModifier_whenTaggedButtonClicked_thenOnActionInvoked() {
        var calls = 0
        composeRule.setContent {
            VivTheme {
                VivEmptyState(
                    VivIcons.PersonAdd,
                    "No contacts yet",
                    "Add someone.",
                    actionText = "Add a contact",
                    onAction = { calls++ },
                    actionButtonModifier = Modifier.testTag("emptyAction"),
                )
            }
        }
        composeRule.onNodeWithTag("emptyAction").performClick()
        assertThat(calls).isEqualTo(1)
    }
}
