package cat.xlagunas.designsystem.components

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import assertk.assertThat
import assertk.assertions.isEqualTo
import cat.xlagunas.designsystem.theme.VivTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VivRequestCardTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var accepts = 0
    private var rejects = 0

    private fun show() {
        composeRule.setContent {
            VivTheme {
                VivRequestCard(
                    name = "Alan Turing",
                    username = "alan",
                    acceptText = "Accept",
                    onAccept = { accepts++ },
                    onReject = { rejects++ },
                    rejectContentDescription = "Reject request",
                )
            }
        }
    }

    @Test
    fun givenRequestCard_whenAcceptClicked_thenOnlyOnAcceptInvoked() {
        show()
        composeRule.onNodeWithText("Accept").performClick()
        assertThat(accepts).isEqualTo(1)
        assertThat(rejects).isEqualTo(0)
    }

    @Test
    fun givenRequestCard_whenRejectClicked_thenOnlyOnRejectInvoked() {
        show()
        composeRule.onNodeWithContentDescription("Reject request").performClick()
        assertThat(rejects).isEqualTo(1)
        assertThat(accepts).isEqualTo(0)
    }
}
