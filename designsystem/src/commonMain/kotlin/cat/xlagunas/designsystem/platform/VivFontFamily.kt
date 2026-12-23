package cat.xlagunas.designsystem.platform

import androidx.compose.ui.text.font.FontFamily

/**
 * The font used by every Viv text style. Platform seam: on Android it is the system default
 * font; it becomes an `expect val` in the KMP migration, where iOS resolves it to the SF Pro
 * system font.
 */
val vivFontFamily: FontFamily = FontFamily.Default
