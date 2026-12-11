package cat.xlagunas.conference.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
}
