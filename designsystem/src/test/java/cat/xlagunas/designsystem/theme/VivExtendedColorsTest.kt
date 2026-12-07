package cat.xlagunas.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThanOrEqualTo
import org.junit.Test
import kotlin.math.pow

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

    private fun luminance(c: Color): Double {
        fun lin(v: Float): Double = v.toDouble().let { if (it <= 0.03928) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
        return 0.2126 * lin(c.red) + 0.7152 * lin(c.green) + 0.0722 * lin(c.blue)
    }

    private fun contrast(
        a: Color,
        b: Color,
    ): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }
}
