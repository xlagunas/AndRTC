package cat.xlagunas.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cat.xlagunas.designsystem.theme.VivExtendedColors
import cat.xlagunas.designsystem.theme.VivTheme

/**
 * Default call-to-action: the inverted pill (`primary` / `onPrimary`). With [live] it turns rec red,
 * reserved for things that are live (calls, add contact).
 */
@Composable
fun VivPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    live: Boolean = false,
) {
    val (container, content) = vivPrimaryButtonColorPair(MaterialTheme.colorScheme, VivTheme.colors, live)
    VivPillButton(text, onClick, modifier, enabled, container, content)
}

/** Low-emphasis pill on `surfaceContainerHigh`; never uses Material `secondary`, which is rec red here. */
@Composable
fun VivSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val (container, content) = vivSecondaryButtonColorPair(MaterialTheme.colorScheme)
    VivPillButton(text, onClick, modifier, enabled, container, content)
}

/** Returns (container, content) for the primary button. */
internal fun vivPrimaryButtonColorPair(
    scheme: ColorScheme,
    extended: VivExtendedColors,
    live: Boolean,
): Pair<Color, Color> = if (live) extended.rec to extended.onRec else scheme.primary to scheme.onPrimary

/** Returns (container, content) for the secondary button. */
internal fun vivSecondaryButtonColorPair(scheme: ColorScheme): Pair<Color, Color> = scheme.surfaceContainerHigh to scheme.onSurface

@Composable
private fun VivPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    container: Color,
    content: Color,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
    ) {
        Text(text = text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Preview
@Composable
private fun VivButtonsPreviewLight() {
    VivTheme(darkTheme = false) { Surface { ButtonsPreviewColumn() } }
}

@Preview
@Composable
private fun VivButtonsPreviewDark() {
    VivTheme(darkTheme = true) { Surface { ButtonsPreviewColumn() } }
}

@Composable
private fun ButtonsPreviewColumn() {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        VivPrimaryButton(text = "Log in", onClick = {}) // hardcoded-ok: preview sample
        VivPrimaryButton(text = "Add a contact", onClick = {}, live = true) // hardcoded-ok: preview sample
        VivSecondaryButton(text = "Not now", onClick = {}) // hardcoded-ok: preview sample
        VivPrimaryButton(text = "Log in", onClick = {}, enabled = false) // hardcoded-ok: preview sample
    }
}
