package cat.xlagunas.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

object VivTheme {
    val colors: VivExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalVivExtendedColors.current
}

@Composable
fun VivTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalVivExtendedColors provides if (darkTheme) VivDarkExtendedColors else VivLightExtendedColors,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) VivDarkColors else VivLightColors,
            typography = VivTypography,
            content = content,
        )
    }
}
