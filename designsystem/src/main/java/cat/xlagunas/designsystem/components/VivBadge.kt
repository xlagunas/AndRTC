package cat.xlagunas.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cat.xlagunas.designsystem.R
import cat.xlagunas.designsystem.theme.VivTheme

/** Red count pill for pending items. Renders nothing when [count] is not positive; shows "99+" above 99. */
@Composable
fun VivBadge(
    count: Int,
    modifier: Modifier = Modifier,
) {
    if (count <= 0) return
    val text = if (count > 99) stringResource(R.string.viv_badge_overflow) else count.toString()
    Text(
        text = text,
        modifier =
            modifier
                .semantics { contentDescription = text }
                .widthIn(min = 20.dp)
                .clip(RoundedCornerShape(50))
                .background(VivTheme.colors.rec)
                .padding(horizontal = 6.dp, vertical = 1.dp),
        color = VivTheme.colors.onRec,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )
}

@Preview
@Composable
private fun VivBadgePreviewLight() {
    VivTheme(darkTheme = false) { Surface { BadgePreviewRow() } }
}

@Preview
@Composable
private fun VivBadgePreviewDark() {
    VivTheme(darkTheme = true) { Surface { BadgePreviewRow() } }
}

@Composable
private fun BadgePreviewRow() {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        VivBadge(1)
        VivBadge(12)
        VivBadge(150)
    }
}
