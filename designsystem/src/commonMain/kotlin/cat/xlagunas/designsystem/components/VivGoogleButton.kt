package cat.xlagunas.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.google_g
import org.jetbrains.compose.resources.painterResource

/**
 * "Continue with Google", with the colours of Google's sign-in branding guidelines
 * (developers.google.com/identity/branding-guidelines). The logo is the "G" of
 * Google's own button images, without their background.
 */
@Composable
fun VivGoogleButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val container = if (dark) Color(0xFF131314) else Color.White
    val border = if (dark) Color(0xFF8E918F) else Color(0xFF747775)
    val content = if (dark) Color(0xFFE3E3E3) else Color(0xFF1F1F1F)
    Button(
        onClick = onClick,
        // Dimmed as a whole when disabled: Google's colours must not be changed one by one.
        modifier = modifier.heightIn(min = 48.dp).alpha(if (enabled) 1f else 0.38f),
        enabled = enabled,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, border),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = container,
                contentColor = content,
                disabledContainerColor = container,
                disabledContentColor = content,
            ),
        contentPadding = PaddingValues(horizontal = 12.dp),
    ) {
        Image(painterResource(Res.drawable.google_g), contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(text = text, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
    }
}
