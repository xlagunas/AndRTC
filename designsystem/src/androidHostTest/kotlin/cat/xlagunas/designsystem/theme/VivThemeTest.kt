package cat.xlagunas.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import assertk.assertThat
import assertk.assertions.isEqualTo
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VivThemeTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun backgroundInTheme(): Color {
        var background = Color.Unspecified
        composeRule.setContent { VivTheme { background = MaterialTheme.colorScheme.background } }
        composeRule.waitForIdle()
        return background
    }

    @Test
    @Config(qualifiers = "+night")
    fun givenNightQualifier_whenVivTheme_thenDarkSchemeIsUsed() {
        assertThat(backgroundInTheme()).isEqualTo(VivDarkColors.background)
    }

    @Test
    @Config(qualifiers = "+notnight")
    fun givenDayQualifier_whenVivTheme_thenLightSchemeIsUsed() {
        assertThat(backgroundInTheme()).isEqualTo(VivLightColors.background)
    }
}
