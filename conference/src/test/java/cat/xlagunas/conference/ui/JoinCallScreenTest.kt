package cat.xlagunas.conference.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import assertk.assertThat
import assertk.assertions.isEqualTo
import cat.xlagunas.conference.ComponentActivityRegistrationRule
import cat.xlagunas.conference.captureVivScreenshot
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h900dp")
class JoinCallScreenTest {
    private val composeRule = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(ComponentActivityRegistrationRule()).around(composeRule)

    private var joinCalls = 0
    private var cancelCalls = 0

    // Robolectric cannot read this dynamic feature's resources, so the copy is passed in.
    private val content: @androidx.compose.runtime.Composable () -> Unit = {
        JoinCallScreenContent(
            title = "Join call?",
            body = "You opened a link to a Viv call. Your camera and microphone turn on when you join.",
            joinText = "Join",
            cancelText = "Cancel",
            onJoin = { joinCalls++ },
            onCancel = { cancelCalls++ },
        )
    }

    @Test
    fun givenExternalLink_thenMatchesBaseline() {
        // Always dark, like the call screen it opens.
        composeRule.captureVivScreenshot(name = "join_call", darkTheme = true, content = content)

        composeRule.onNodeWithText("Join call?").assertExists()
        composeRule.onNodeWithTag("join_call_join_button").assertExists()
        composeRule.onNodeWithTag("join_call_cancel_button").assertExists()
    }

    @Test
    fun givenExternalLink_whenTapJoin_thenJoinCalledOnly() {
        composeRule.setContent(content)

        composeRule.onNodeWithTag("join_call_join_button").performClick()

        assertThat(joinCalls).isEqualTo(1)
        assertThat(cancelCalls).isEqualTo(0)
    }

    @Test
    fun givenExternalLink_whenTapCancel_thenCancelCalledOnly() {
        composeRule.setContent(content)

        composeRule.onNodeWithTag("join_call_cancel_button").performClick()

        assertThat(cancelCalls).isEqualTo(1)
        assertThat(joinCalls).isEqualTo(0)
    }

    @Test
    fun givenScreenOverACall_whenTapEmptyArea_thenTouchDoesNotReachTheContentUnderneath() {
        var underneathTaps = 0
        composeRule.setContent {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Red).clickable { underneathTaps++ })
                content()
            }
        }

        // The top-left corner is inside the screen but outside every button.
        composeRule.onNodeWithTag("join_call_screen").performTouchInput { click(Offset(2f, 2f)) }

        assertThat(underneathTaps).isEqualTo(0)
        assertThat(joinCalls).isEqualTo(0)
        assertThat(cancelCalls).isEqualTo(0)
    }
}
