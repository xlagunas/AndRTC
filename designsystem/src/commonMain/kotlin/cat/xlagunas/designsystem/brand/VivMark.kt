package cat.xlagunas.designsystem.brand

import androidx.compose.foundation.Image
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import cat.xlagunas.designsystem.theme.VivBrandColors

private const val BRACKETS = "M9 6H4v28h5M31 6h5v28h-5"
private const val V_SHAPE = "M13.5 13l6.5 15 6.5-15"
private const val REC_DOT = "M6.9 10.5a2.6 2.6 0 1 0 5.2 0a2.6 2.6 0 1 0 -5.2 0Z"

/** The Viv mark (see docs/brand/viv-mark.svg). Brackets and V use [color]; the rec dot is always red. */
fun vivMarkVector(color: Color): ImageVector =
    ImageVector
        .Builder(
            name = "VivMark",
            defaultWidth = 40.dp,
            defaultHeight = 40.dp,
            viewportWidth = 40f,
            viewportHeight = 40f,
        ).addPath(
            pathData = addPathNodes(BRACKETS),
            stroke = SolidColor(color),
            strokeLineWidth = 2.4f,
            strokeLineCap = StrokeCap.Square,
        ).addPath(
            pathData = addPathNodes(V_SHAPE),
            stroke = SolidColor(color),
            strokeLineWidth = 3.4f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).addPath(
            pathData = addPathNodes(REC_DOT),
            fill = SolidColor(VivBrandColors.Rec),
        ).build()

@Composable
fun VivMark(
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
    contentDescription: String? = null,
) {
    Image(
        painter = rememberVectorPainter(remember(color) { vivMarkVector(color) }),
        contentDescription = contentDescription,
        modifier = modifier,
    )
}
