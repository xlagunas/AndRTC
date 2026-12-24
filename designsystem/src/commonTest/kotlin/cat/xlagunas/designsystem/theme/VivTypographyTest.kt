package cat.xlagunas.designsystem.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import assertk.assertThat
import assertk.assertions.isEqualTo
import cat.xlagunas.designsystem.platform.vivFontFamily
import kotlin.test.Test

class VivTypographyTest {
    private fun TextStyle.sizeAndWeight() = fontSize to fontWeight

    @Test
    fun givenTypography_thenScreenTitlesAre26To32SpBold() {
        assertThat(VivTypography.headlineLarge.sizeAndWeight()).isEqualTo(32.sp to FontWeight.Bold)
        assertThat(VivTypography.headlineMedium.sizeAndWeight()).isEqualTo(28.sp to FontWeight.Bold)
        assertThat(VivTypography.headlineSmall.sizeAndWeight()).isEqualTo(26.sp to FontWeight.Bold)
    }

    @Test
    fun givenTypography_thenListTextIs15To16Sp() {
        assertThat(VivTypography.titleMedium.sizeAndWeight()).isEqualTo(16.sp to FontWeight.Medium)
        assertThat(VivTypography.bodyLarge.sizeAndWeight()).isEqualTo(16.sp to FontWeight.Normal)
        assertThat(VivTypography.bodyMedium.sizeAndWeight()).isEqualTo(15.sp to FontWeight.Normal)
    }

    @Test
    fun givenTypography_thenSecondaryTextIs12To13Sp() {
        assertThat(VivTypography.bodySmall.sizeAndWeight()).isEqualTo(13.sp to FontWeight.Normal)
        assertThat(VivTypography.labelMedium.sizeAndWeight()).isEqualTo(13.sp to FontWeight.Medium)
        assertThat(VivTypography.labelSmall.sizeAndWeight()).isEqualTo(12.sp to FontWeight.Medium)
    }

    @Test
    fun givenTypography_thenEveryStyleUsesThePlatformFont() {
        val t = VivTypography
        val styles =
            listOf(
                t.displayLarge, t.displayMedium, t.displaySmall,
                t.headlineLarge, t.headlineMedium, t.headlineSmall,
                t.titleLarge, t.titleMedium, t.titleSmall,
                t.bodyLarge, t.bodyMedium, t.bodySmall,
                t.labelLarge, t.labelMedium, t.labelSmall,
            )
        assertThat(styles.size).isEqualTo(15)
        styles.forEach { assertThat(it.fontFamily).isEqualTo(vivFontFamily) }
    }
}
