package cat.xlagunas.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThanOrEqualTo
import cat.xlagunas.designsystem.contrast
import kotlin.test.Test

class VivExtendedColorsTest {
    private val themes = listOf("light" to VivLightExtendedColors, "dark" to VivDarkExtendedColors)

    @Test
    fun givenLightAndDarkExtendedColors_whenReadingRec_thenEqualsBrandRec() {
        themes.forEach { (name, colors) ->
            assertThat(colors.rec.toArgb(), name).isEqualTo(VivBrandColors.Rec.toArgb())
        }
    }

    @Test
    fun givenExtendedColors_whenComparingOnRecToRec_thenContrastIsAtLeast4_5() {
        themes.forEach { (name, colors) ->
            assertThat(contrast(colors.rec, colors.onRec), name).isGreaterThanOrEqualTo(4.5)
        }
    }

    @Test
    fun givenCallBarColors_whenComparingOnCallBarToCallBarOverBlack_thenContrastIsAtLeast4_5() {
        themes.forEach { (name, colors) ->
            val container = colors.callBarContainer.compositeOver(Color.Black)
            assertThat(contrast(container, colors.onCallBar), name).isGreaterThanOrEqualTo(4.5)
        }
    }
}
