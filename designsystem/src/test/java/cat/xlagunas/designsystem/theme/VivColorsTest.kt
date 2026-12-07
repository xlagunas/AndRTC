package cat.xlagunas.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThanOrEqualTo
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.pow

class VivColorsTest {
    private fun parse(path: String): Map<String, Color> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(path))
        val nodes = doc.getElementsByTagName("color")
        return (0 until nodes.length).associate {
            val e = nodes.item(it) as Element
            e.getAttribute("name") to Color(("FF" + e.textContent.trim().removePrefix("#")).toLong(16).toInt())
        }
    }

    private val light = parse("../core/src/main/res/values/colors.xml")
    private val dark = light + parse("../core/src/main/res/values-night/colors.xml")

    private data class Row(
        val role: String,
        val accessor: (ColorScheme) -> Color,
        val lightToken: String,
        val darkToken: String = lightToken,
    )

    private val rows =
        listOf(
            Row("primary", { it.primary }, "viv_primary"),
            Row("onPrimary", { it.onPrimary }, "viv_on_primary"),
            Row("primaryContainer", { it.primaryContainer }, "viv_surface_variant"),
            Row("onPrimaryContainer", { it.onPrimaryContainer }, "viv_primary"),
            Row("inversePrimary", { it.inversePrimary }, "viv_on_inverse_surface"),
            Row("secondary", { it.secondary }, "viv_secondary"),
            Row("onSecondary", { it.onSecondary }, "viv_on_secondary"),
            Row("secondaryContainer", { it.secondaryContainer }, "viv_surface_variant"),
            Row("onSecondaryContainer", { it.onSecondaryContainer }, "viv_on_surface_variant"),
            Row("tertiary", { it.tertiary }, "viv_secondary"),
            Row("onTertiary", { it.onTertiary }, "viv_on_secondary"),
            Row("tertiaryContainer", { it.tertiaryContainer }, "viv_surface_variant"),
            Row("onTertiaryContainer", { it.onTertiaryContainer }, "viv_on_surface_variant"),
            Row("background", { it.background }, "viv_background"),
            Row("onBackground", { it.onBackground }, "viv_on_background"),
            Row("surface", { it.surface }, "viv_background"),
            Row("onSurface", { it.onSurface }, "viv_on_background"),
            Row("surfaceVariant", { it.surfaceVariant }, "viv_surface_variant"),
            Row("onSurfaceVariant", { it.onSurfaceVariant }, "viv_on_surface_variant"),
            Row("surfaceTint", { it.surfaceTint }, "viv_primary"),
            Row("inverseSurface", { it.inverseSurface }, "viv_inverse_surface"),
            Row("inverseOnSurface", { it.inverseOnSurface }, "viv_on_inverse_surface"),
            Row("error", { it.error }, "viv_rec"),
            Row("onError", { it.onError }, "viv_on_secondary"),
            Row("errorContainer", { it.errorContainer }, "viv_rec"),
            Row("onErrorContainer", { it.onErrorContainer }, "viv_on_secondary"),
            Row("outline", { it.outline }, "viv_on_surface_variant"),
            Row("outlineVariant", { it.outlineVariant }, "viv_outline"),
            Row("surfaceContainerLowest", { it.surfaceContainerLowest }, "viv_surface_container"),
            Row("surfaceContainerLow", { it.surfaceContainerLow }, "viv_surface_container"),
            Row("surfaceContainer", { it.surfaceContainer }, "viv_surface_container"),
            Row("surfaceContainerHigh", { it.surfaceContainerHigh }, "viv_surface_container"),
            Row("surfaceContainerHighest", { it.surfaceContainerHighest }, "viv_surface_container"),
            Row("surfaceBright", { it.surfaceBright }, "viv_surface_container", "viv_surface_variant"),
            Row("surfaceDim", { it.surfaceDim }, "viv_surface_variant", "viv_background"),
        )

    @Test
    fun givenXmlTheme_whenLightScheme_thenEveryRoleMatchesItsToken() {
        rows.forEach {
            assertThat(it.accessor(VivLightColors), it.role).isEqualTo(light.getValue(it.lightToken))
        }
    }

    @Test
    fun givenXmlTheme_whenDarkScheme_thenEveryRoleMatchesItsToken() {
        rows.forEach {
            assertThat(it.accessor(VivDarkColors), it.role).isEqualTo(dark.getValue(it.darkToken))
        }
    }

    @Test
    fun givenBrandColors_thenTheyMatchXmlBrandTokens() {
        assertThat(VivBrandColors.Tinta).isEqualTo(light.getValue("viv_tinta"))
        assertThat(VivBrandColors.Rec).isEqualTo(light.getValue("viv_rec"))
    }

    @Test
    fun givenEachScheme_whenOnColourOverItsBackground_thenContrastIsAtLeastAa() {
        val pairs =
            listOf<Triple<String, (ColorScheme) -> Color, (ColorScheme) -> Color>>(
                Triple("primary", { it.primary }, { it.onPrimary }),
                Triple("secondary", { it.secondary }, { it.onSecondary }),
                Triple("primaryContainer", { it.primaryContainer }, { it.onPrimaryContainer }),
                Triple("secondaryContainer", { it.secondaryContainer }, { it.onSecondaryContainer }),
                Triple("background", { it.background }, { it.onBackground }),
                Triple("surface", { it.surface }, { it.onSurface }),
                Triple("surfaceVariant", { it.surfaceVariant }, { it.onSurfaceVariant }),
                Triple("surfaceContainer", { it.surfaceContainer }, { it.onSurface }),
                Triple("inverseSurface", { it.inverseSurface }, { it.inverseOnSurface }),
                Triple("error", { it.error }, { it.onError }),
                Triple("errorContainer", { it.errorContainer }, { it.onErrorContainer }),
            )
        listOf("light" to VivLightColors, "dark" to VivDarkColors).forEach { (name, scheme) ->
            pairs.forEach { (role, bg, fg) ->
                assertThat(contrast(bg(scheme), fg(scheme)), "$name $role").isGreaterThanOrEqualTo(4.5)
            }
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
