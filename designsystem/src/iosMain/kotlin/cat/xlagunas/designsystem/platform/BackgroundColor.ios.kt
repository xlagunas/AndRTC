package cat.xlagunas.designsystem.platform

import androidx.compose.ui.graphics.Color
import cat.xlagunas.designsystem.theme.VivDarkColors
import cat.xlagunas.designsystem.theme.VivLightColors
import platform.UIKit.UIColor
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.colorWithDynamicProvider

/** The background of every Viv screen, for the UIKit views that can be seen behind them. It follows dark mode. */
fun vivBackgroundColor(): UIColor =
    UIColor.colorWithDynamicProvider { traits ->
        val dark = traits?.userInterfaceStyle == UIUserInterfaceStyle.UIUserInterfaceStyleDark
        (if (dark) VivDarkColors else VivLightColors).background.toUIColor()
    }

private fun Color.toUIColor() = UIColor(red = red.toDouble(), green = green.toDouble(), blue = blue.toDouble(), alpha = alpha.toDouble())
