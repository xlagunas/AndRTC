package cat.xlagunas.designsystem.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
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
class VivHomeTopBarTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var clicks = 0

    private fun show() {
        composeRule.setContent {
            VivTheme {
                VivHomeTopBar("Viv", "Xavi Lagunas", "xlagunas", { clicks++ }, "Open profile")
            }
        }
    }

    @Test
    fun givenHomeTopBar_whenShown_thenShowsTitle() {
        show()
        composeRule.onNodeWithText("Viv").assertIsDisplayed()
    }

    @Test
    fun givenHomeTopBar_whenAvatarClicked_thenOnAvatarClickInvokedOnce() {
        show()
        composeRule.onNodeWithContentDescription("Open profile").performClick()
        assertThat(clicks).isEqualTo(1)
    }

    @Test
    fun givenHomeTopBar_whenShown_thenAvatarButtonHasOnlyItsContentDescription() {
        show()
        composeRule.onAllNodesWithText("XL").assertCountEquals(0)
        composeRule.onNodeWithContentDescription("Open profile").assertIsDisplayed()
    }

    @Test
    fun givenAvatarButtonModifier_whenTaggedButtonClicked_thenOnAvatarClick() {
        composeRule.setContent {
            VivTheme {
                VivHomeTopBar(
                    "Viv",
                    "Xavi Lagunas",
                    "xlagunas",
                    { clicks++ },
                    "Open profile",
                    avatarButtonModifier = Modifier.testTag("avatar"),
                )
            }
        }
        composeRule.onNodeWithTag("avatar").performClick()
        assertThat(clicks).isEqualTo(1)
    }
}
