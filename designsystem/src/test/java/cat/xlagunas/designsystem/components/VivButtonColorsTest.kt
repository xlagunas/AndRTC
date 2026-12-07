package cat.xlagunas.designsystem.components

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThanOrEqualTo
import assertk.assertions.isNotEqualTo
import cat.xlagunas.designsystem.theme.VivDarkColors
import cat.xlagunas.designsystem.theme.VivDarkExtendedColors
import cat.xlagunas.designsystem.theme.VivLightColors
import cat.xlagunas.designsystem.theme.VivLightExtendedColors
import org.junit.Test
import kotlin.math.pow

class VivButtonColorsTest {
    private val themes =
        listOf(
            Triple("light", VivLightColors, VivLightExtendedColors),
            Triple("dark", VivDarkColors, VivDarkExtendedColors),
        )

    @Test
    fun givenAnyTheme_whenPrimaryPair_thenContrastIsAtLeast4_5() {
        themes.forEach { (name, scheme, extended) ->
            val (container, content) = vivPrimaryButtonColorPair(scheme, extended, live = false)
            assertThat(contrast(container, content), name).isGreaterThanOrEqualTo(4.5)
        }
    }

    @Test
    fun givenAnyTheme_whenLivePair_thenContrastIsAtLeast4_5() {
        themes.forEach { (name, scheme, extended) ->
            val (container, content) = vivPrimaryButtonColorPair(scheme, extended, live = true)
            assertThat(contrast(container, content), name).isGreaterThanOrEqualTo(4.5)
        }
    }

    @Test
    fun givenAnyTheme_whenSecondaryPair_thenContrastIsAtLeast4_5() {
        themes.forEach { (name, scheme, _) ->
            val (container, content) = vivSecondaryButtonColorPair(scheme)
            assertThat(contrast(container, content), name).isGreaterThanOrEqualTo(4.5)
        }
    }

    @Test
    fun givenLightScheme_whenPrimary_thenContainerIsTinta() {
        val (container, _) = vivPrimaryButtonColorPair(VivLightColors, VivLightExtendedColors, live = false)
        assertThat(container.toArgb()).isEqualTo(0xFF141A2E.toInt())
    }

    @Test
    fun givenDarkScheme_whenPrimary_thenContainerIsLightPill() {
        val (container, _) = vivPrimaryButtonColorPair(VivDarkColors, VivDarkExtendedColors, live = false)
        assertThat(container.toArgb()).isEqualTo(0xFFEEF1F8.toInt())
    }

    @Test
    fun givenAnyScheme_whenLive_thenContainerIsRec() {
        themes.forEach { (name, scheme, extended) ->
            val (container, content) = vivPrimaryButtonColorPair(scheme, extended, live = true)
            assertThat(container.toArgb(), name).isEqualTo(extended.rec.toArgb())
            assertThat(content.toArgb(), name).isEqualTo(extended.onRec.toArgb())
        }
    }

    @Test
    fun givenAnyScheme_whenSecondary_thenContainerIsNotRec() {
        themes.forEach { (name, scheme: ColorScheme, extended) ->
            val (container, _) = vivSecondaryButtonColorPair(scheme)
            assertThat(container.toArgb(), name).isNotEqualTo(extended.rec.toArgb())
            assertThat(container.toArgb(), name).isNotEqualTo(scheme.secondary.toArgb())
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
