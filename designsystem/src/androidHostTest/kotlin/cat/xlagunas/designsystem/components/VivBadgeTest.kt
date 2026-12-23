package cat.xlagunas.designsystem.components

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import cat.xlagunas.designsystem.theme.VivTheme
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
class VivBadgeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun givenCount3_whenBadge_thenShowsCount() {
        composeRule.setContent { VivTheme { VivBadge(count = 3) } }
        composeRule.onNodeWithText("3").assertIsDisplayed()
    }

    @Test
    fun givenCount0_whenBadge_thenRendersNothing() {
        composeRule.setContent { VivTheme { VivBadge(count = 0) } }
        composeRule.onAllNodes(hasText("0")).assertCountEquals(0)
        composeRule.onAllNodesWithText("", substring = true).assertCountEquals(0)
    }

    @Test
    fun givenNegativeCount_whenBadge_thenRendersNothing() {
        composeRule.setContent { VivTheme { VivBadge(count = -1) } }
        composeRule.onAllNodes(hasText("-1")).assertCountEquals(0)
        composeRule.onAllNodesWithText("", substring = true).assertCountEquals(0)
    }

    @Test
    fun givenCount150_whenBadge_thenShows99Plus() {
        composeRule.setContent { VivTheme { VivBadge(count = 150) } }
        composeRule.onNodeWithText("99+").assertIsDisplayed()
    }
}
