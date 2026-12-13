package cat.xlagunas.conference.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cat.xlagunas.designsystem.theme.VivTheme

private const val PULSE_MILLIS = 900

/**
 * The red rec dot. When [pulsing] its halo grows and fades in a loop; [animate] = false freezes
 * the pulse at its brightest frame (for screenshots, where an infinite animation never idles).
 */
@Composable
internal fun RecDot(
    pulsing: Boolean,
    modifier: Modifier = Modifier,
    dotSize: Dp = 8.dp,
    animate: Boolean = true,
) {
    val color = VivTheme.colors.rec
    val haloSize = dotSize * 2
    val pulse =
        if (pulsing && animate) {
            val transition = rememberInfiniteTransition(label = "recDot") // hardcoded-ok: animation inspector label
            val value by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(PULSE_MILLIS, easing = LinearEasing), RepeatMode.Reverse),
                // hardcoded-ok: animation inspector label
                label = "recDotPulse",
            )
            value
        } else {
            0f
        }
    Canvas(modifier.size(if (pulsing) haloSize else dotSize)) {
        val dotRadius = dotSize.toPx() / 2
        if (pulsing) {
            val haloRadius = dotRadius + (size.minDimension / 2 - dotRadius) * (0.6f + 0.4f * pulse)
            drawCircle(color = color.copy(alpha = 0.35f * (1f - pulse)), radius = haloRadius)
        }
        drawCircle(color = color, radius = dotRadius)
    }
}

/** Viewfinder brackets in the four corners of the area this fills, as in the Viv mark. */
@Composable
internal fun ViewfinderCorners(
    modifier: Modifier = Modifier,
    color: Color = Color.White.copy(alpha = 0.85f),
    armLength: Dp = 28.dp,
    strokeWidth: Dp = 2.dp,
) {
    Canvas(modifier) {
        val arm = armLength.toPx()
        val stroke = strokeWidth.toPx()
        val inset = stroke / 2
        val right = size.width - inset
        val bottom = size.height - inset

        fun bracket(
            corner: Offset,
            horizontalEnd: Offset,
            verticalEnd: Offset,
        ) {
            drawLine(color, corner, horizontalEnd, stroke, StrokeCap.Square)
            drawLine(color, corner, verticalEnd, stroke, StrokeCap.Square)
        }
        bracket(Offset(inset, inset), Offset(inset + arm, inset), Offset(inset, inset + arm))
        bracket(Offset(right, inset), Offset(right - arm, inset), Offset(right, inset + arm))
        bracket(Offset(inset, bottom), Offset(inset + arm, bottom), Offset(inset, bottom - arm))
        bracket(Offset(right, bottom), Offset(right - arm, bottom), Offset(right, bottom - arm))
    }
}
