package cat.xlagunas.user.notifications

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import assertk.assertThat
import assertk.assertions.containsExactly
import cat.xlagunas.designsystem.theme.VivTheme
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NotificationsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val clicks = mutableListOf<String>()

    private fun show() =
        composeRule.setContent {
            VivTheme { NotificationsScreen(onAllow = { clicks += "allow" }, onNotNow = { clicks += "not now" }) }
        }

    @Test
    fun givenPage_whenAllowTapped_thenOnlyAllowCalled() {
        show()

        composeRule.onNodeWithTag("notifications_allow_button").performClick()

        assertThat(clicks).containsExactly("allow")
    }

    @Test
    fun givenPage_whenNotNowTapped_thenOnlyNotNowCalled() {
        show()

        composeRule.onNodeWithTag("notifications_not_now_button").performClick()

        assertThat(clicks).containsExactly("not now")
    }
}
