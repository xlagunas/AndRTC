package cat.xlagunas.designsystem

import androidx.compose.ui.graphics.Color
import assertk.assertThat
import assertk.assertions.isEqualTo
import cat.xlagunas.designsystem.platform.vivBackgroundColor
import cat.xlagunas.designsystem.theme.VivDarkColors
import cat.xlagunas.designsystem.theme.VivLightColors
import kotlinx.cinterop.DoubleVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.UIKit.UITraitCollection
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.resolvedColorWithTraitCollection
import kotlin.test.Test

@OptIn(ExperimentalForeignApi::class)
class BackgroundColorIosTest {
    private fun background(style: UIUserInterfaceStyle): Color =
        memScoped {
            val (red, green, blue, alpha) = List(4) { alloc<DoubleVar>() }
            vivBackgroundColor()
                .resolvedColorWithTraitCollection(UITraitCollection.traitCollectionWithUserInterfaceStyle(style))
                .getRed(red.ptr, green.ptr, blue.ptr, alpha.ptr)
            Color(red.value.toFloat(), green.value.toFloat(), blue.value.toFloat(), alpha.value.toFloat())
        }

    @Test
    fun givenLightMode_whenBackgroundRead_thenItIsTheOneOfTheTheme() {
        assertThat(background(UIUserInterfaceStyle.UIUserInterfaceStyleLight)).isEqualTo(VivLightColors.background)
    }

    @Test
    fun givenDarkMode_whenBackgroundRead_thenItIsTheOneOfTheTheme() {
        assertThat(background(UIUserInterfaceStyle.UIUserInterfaceStyleDark)).isEqualTo(VivDarkColors.background)
    }
}
