package cat.xlagunas.designsystem.components

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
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
class VivGoogleButtonTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var clicks = 0

    private fun show(enabled: Boolean) {
        composeRule.setContent {
            VivTheme { VivGoogleButton(text = "Continue with Google", onClick = { clicks++ }, enabled = enabled) }
        }
    }

    @Test
    fun givenEnabled_whenClicked_thenOnClickInvokedOnce() {
        show(enabled = true)

        composeRule.onNodeWithText("Continue with Google").performClick()

        assertThat(clicks).isEqualTo(1)
    }

    @Test
    fun givenDisabled_whenClicked_thenNothing() {
        show(enabled = false)

        composeRule.onNodeWithText("Continue with Google").assertIsNotEnabled().performClick()

        assertThat(clicks).isEqualTo(0)
    }
}
