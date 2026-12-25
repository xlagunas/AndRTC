package cat.xlagunas.designsystem.components

import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import assertk.assertThat
import assertk.assertions.isEqualTo
import cat.xlagunas.designsystem.theme.VivTheme
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test

/** People type names, usernames and passwords in these fields: the keyboard must not change them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VivTextInputTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun givenTextField_whenFocused_thenKeyboardDoesNotCorrect() {
        val inputType = inputTypeOf { VivTextField("", {}, label = "Username", modifier = Modifier.testTag(TAG)) }

        assertThat(inputType and InputType.TYPE_TEXT_FLAG_AUTO_CORRECT).isEqualTo(0)
    }

    @Test
    fun givenSearchField_whenFocused_thenKeyboardDoesNotCorrect() {
        val inputType =
            inputTypeOf {
                VivSearchField("", {}, placeholder = "Search", clearContentDescription = "Clear", modifier = Modifier.testTag(TAG))
            }

        assertThat(inputType and InputType.TYPE_TEXT_FLAG_AUTO_CORRECT).isEqualTo(0)
    }

    /** What the focused [field] asks the keyboard for. */
    @OptIn(ExperimentalComposeUiApi::class)
    private fun inputTypeOf(field: @Composable () -> Unit): Int {
        val editor = EditorInfo()
        composeRule.setContent {
            InterceptPlatformTextInput(
                interceptor = { request, next ->
                    request.createInputConnection(editor)
                    next.startInputMethod(request)
                },
            ) { VivTheme { field() } }
        }
        composeRule.onNodeWithTag(TAG).performClick()
        composeRule.waitUntil { editor.inputType != InputType.TYPE_NULL }
        return editor.inputType
    }

    private companion object {
        const val TAG = "field"
    }
}
