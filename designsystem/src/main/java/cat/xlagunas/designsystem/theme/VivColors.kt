package cat.xlagunas.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Values mirror core/src/androidMain/res/values(-night)/colors.xml; VivColorsTest keeps them in sync.
private val Tinta = VivBrandColors.Tinta
private val Rec = VivBrandColors.Rec
private val White = Color(0xFFFFFFFF)

private val LightBackground = Color(0xFFF6F7FB)
private val LightSurfaceContainer = Color(0xFFFFFFFF)
private val LightSurfaceVariant = Color(0xFFE6EAF4)
private val LightOnSurfaceVariant = Color(0xFF5B6480)
private val LightOutline = Color(0xFFD5DAE8)
private val LightOnInverseSurface = Color(0xFFEEF1F8)

private val DarkPrimary = Color(0xFFEEF1F8)
private val DarkSurfaceContainer = Color(0xFF1D2540)
private val DarkSurfaceVariant = Color(0xFF27304F)
private val DarkOnSurfaceVariant = Color(0xFF9AA3BD)
private val DarkOutline = Color(0xFF313B5C)

object VivBrandColors {
    val Tinta: Color = Color(0xFF141A2E)
    val Rec: Color = Color(0xFFE5253A)
}

internal val VivLightColors: ColorScheme =
    lightColorScheme(
        primary = Tinta,
        onPrimary = White,
        primaryContainer = LightSurfaceVariant,
        onPrimaryContainer = Tinta,
        inversePrimary = LightOnInverseSurface,
        secondary = Rec,
        onSecondary = White,
        secondaryContainer = LightSurfaceVariant,
        onSecondaryContainer = LightOnSurfaceVariant,
        tertiary = Rec,
        onTertiary = White,
        tertiaryContainer = LightSurfaceVariant,
        onTertiaryContainer = LightOnSurfaceVariant,
        background = LightBackground,
        onBackground = Tinta,
        surface = LightBackground,
        onSurface = Tinta,
        surfaceVariant = LightSurfaceVariant,
        onSurfaceVariant = LightOnSurfaceVariant,
        surfaceTint = Tinta,
        inverseSurface = Tinta,
        inverseOnSurface = LightOnInverseSurface,
        error = Rec,
        onError = White,
        errorContainer = Rec,
        onErrorContainer = White,
        outline = LightOnSurfaceVariant,
        outlineVariant = LightOutline,
        surfaceBright = LightSurfaceContainer,
        surfaceDim = LightSurfaceVariant,
        surfaceContainerLowest = LightSurfaceContainer,
        surfaceContainerLow = LightSurfaceContainer,
        surfaceContainer = LightSurfaceContainer,
        surfaceContainerHigh = LightSurfaceContainer,
        surfaceContainerHighest = LightSurfaceContainer,
    )

internal val VivDarkColors: ColorScheme =
    darkColorScheme(
        primary = DarkPrimary,
        onPrimary = Tinta,
        primaryContainer = DarkSurfaceVariant,
        onPrimaryContainer = DarkPrimary,
        inversePrimary = Tinta,
        secondary = Rec,
        onSecondary = White,
        secondaryContainer = DarkSurfaceVariant,
        onSecondaryContainer = DarkOnSurfaceVariant,
        tertiary = Rec,
        onTertiary = White,
        tertiaryContainer = DarkSurfaceVariant,
        onTertiaryContainer = DarkOnSurfaceVariant,
        background = Tinta,
        onBackground = DarkPrimary,
        surface = Tinta,
        onSurface = DarkPrimary,
        surfaceVariant = DarkSurfaceVariant,
        onSurfaceVariant = DarkOnSurfaceVariant,
        surfaceTint = DarkPrimary,
        inverseSurface = DarkPrimary,
        inverseOnSurface = Tinta,
        error = Rec,
        onError = White,
        errorContainer = Rec,
        onErrorContainer = White,
        outline = DarkOnSurfaceVariant,
        outlineVariant = DarkOutline,
        surfaceBright = DarkSurfaceVariant,
        surfaceDim = Tinta,
        surfaceContainerLowest = DarkSurfaceContainer,
        surfaceContainerLow = DarkSurfaceContainer,
        surfaceContainer = DarkSurfaceContainer,
        surfaceContainerHigh = DarkSurfaceContainer,
        surfaceContainerHighest = DarkSurfaceContainer,
    )
