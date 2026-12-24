package cat.xlagunas.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import cat.xlagunas.designsystem.platform.vivFontFamily

private fun TextStyle.viv(
    size: TextUnit,
    weight: FontWeight,
) = copy(fontFamily = vivFontFamily, fontSize = size, fontWeight = weight)

private val Defaults = Typography()

internal val VivTypography: Typography =
    Defaults.copy(
        displayLarge = Defaults.displayLarge.copy(fontFamily = vivFontFamily),
        displayMedium = Defaults.displayMedium.copy(fontFamily = vivFontFamily),
        displaySmall = Defaults.displaySmall.copy(fontFamily = vivFontFamily),
        headlineLarge = Defaults.headlineLarge.viv(32.sp, FontWeight.Bold),
        headlineMedium = Defaults.headlineMedium.viv(28.sp, FontWeight.Bold),
        headlineSmall = Defaults.headlineSmall.viv(26.sp, FontWeight.Bold),
        titleLarge = Defaults.titleLarge.copy(fontFamily = vivFontFamily),
        titleMedium = Defaults.titleMedium.viv(16.sp, FontWeight.Medium),
        titleSmall = Defaults.titleSmall.copy(fontFamily = vivFontFamily),
        bodyLarge = Defaults.bodyLarge.viv(16.sp, FontWeight.Normal),
        bodyMedium = Defaults.bodyMedium.viv(15.sp, FontWeight.Normal),
        bodySmall = Defaults.bodySmall.viv(13.sp, FontWeight.Normal),
        labelLarge = Defaults.labelLarge.copy(fontFamily = vivFontFamily),
        labelMedium = Defaults.labelMedium.viv(13.sp, FontWeight.Medium),
        labelSmall = Defaults.labelSmall.viv(12.sp, FontWeight.Medium),
    )
