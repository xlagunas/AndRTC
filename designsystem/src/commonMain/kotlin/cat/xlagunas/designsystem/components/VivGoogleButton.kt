package cat.xlagunas.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * "Continue with Google", with the colours of Google's sign-in branding guidelines
 * (developers.google.com/identity/branding-guidelines). The logo keeps its colours and sits on white.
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
        Box(modifier = Modifier.size(24.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
            Image(imageVector = googleLogo, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(text = text, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
    }
}

/** The standard colour "G", drawn in code. It is not Google's official logo file. */
private val googleLogo: ImageVector by lazy {
    ImageVector
        .Builder(name = "GoogleLogo", defaultWidth = 18.dp, defaultHeight = 18.dp, viewportWidth = 48f, viewportHeight = 48f)
        .apply {
            colouredPath(
                0xFFEA4335,
                "M24 9.5c3.54 0 6.71 1.22 9.21 3.6l6.85-6.85C35.9 2.38 30.47 0 24 0 14.62 0 6.51 5.38 2.56 " +
                    "13.22l7.98 6.19C12.43 13.72 17.74 9.5 24 9.5z",
            )
            colouredPath(
                0xFF4285F4,
                "M46.98 24.55c0-1.57-.15-3.09-.38-4.55H24v9.02h12.94c-.58 2.96-2.26 5.48-4.78 7.18l7.73 6c4.51-4.18 " +
                    "7.09-10.36 7.09-17.65z",
            )
            colouredPath(
                0xFFFBBC05,
                "M10.53 28.59c-.48-1.45-.76-2.99-.76-4.59s.27-3.14.76-4.59l-7.98-6.19C.92 16.46 0 20.12 0 24c0 " +
                    "3.88.92 7.54 2.56 10.78l7.97-6.19z",
            )
            colouredPath(
                0xFF34A853,
                "M24 48c6.48 0 11.93-2.13 15.89-5.81l-7.73-6c-2.15 1.45-4.92 2.3-8.16 2.3-6.26 0-11.57-4.22-13.47-9.91" +
                    "l-7.98 6.19C6.51 42.62 14.62 48 24 48z",
            )
        }.build()
}

private fun ImageVector.Builder.colouredPath(
    color: Long,
    data: String,
) {
    addPath(pathData = addPathNodes(data), fill = SolidColor(Color(color)))
}
