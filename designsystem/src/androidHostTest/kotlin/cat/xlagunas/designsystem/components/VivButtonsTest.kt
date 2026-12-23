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
class VivButtonsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun givenEnabledPrimary_whenClicked_thenOnClickInvokedOnce() {
        var clicks = 0
        composeRule.setContent { VivTheme { VivPrimaryButton(text = "Go", onClick = { clicks++ }) } }
        composeRule.onNodeWithText("Go").performClick()
        assertThat(clicks).isEqualTo(1)
    }

    @Test
    fun givenLivePrimary_whenClicked_thenOnClickInvoked() {
        var clicks = 0
        composeRule.setContent { VivTheme { VivPrimaryButton(text = "Live", onClick = { clicks++ }, live = true) } }
        composeRule.onNodeWithText("Live").performClick()
        assertThat(clicks).isEqualTo(1)
    }

    @Test
    fun givenDisabledPrimary_whenClicked_thenOnClickNotInvokedAndNodeDisabled() {
        var clicks = 0
        composeRule.setContent { VivTheme { VivPrimaryButton(text = "Go", onClick = { clicks++ }, enabled = false) } }
        composeRule.onNodeWithText("Go").assertIsNotEnabled().performClick()
        assertThat(clicks).isEqualTo(0)
    }

    @Test
    fun givenDisabledSecondary_whenClicked_thenOnClickNotInvokedAndNodeDisabled() {
        var clicks = 0
        composeRule.setContent { VivTheme { VivSecondaryButton(text = "Later", onClick = { clicks++ }, enabled = false) } }
        composeRule.onNodeWithText("Later").assertIsNotEnabled().performClick()
        assertThat(clicks).isEqualTo(0)
    }
}
