package cat.xlagunas.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Viv colours that have no Material 3 role. Read them through [VivTheme.colors]. */
@Immutable
data class VivExtendedColors(
    val rec: Color,
    val onRec: Color,
    val callBarContainer: Color,
    val onCallBar: Color,
)

// rgba(24, 24, 28, .78): the translucent bar drawn over the call video.
internal val VivLightExtendedColors =
    VivExtendedColors(
        rec = VivBrandColors.Rec,
        onRec = Color.White,
        callBarContainer = Color(0xC718181C),
        onCallBar = Color(0xFFEEF1F8),
    )

internal val VivDarkExtendedColors = VivLightExtendedColors.copy()

internal val LocalVivExtendedColors = staticCompositionLocalOf { VivLightExtendedColors }
