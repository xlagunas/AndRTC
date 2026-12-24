package cat.xlagunas.call

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import cat.xlagunas.designsystem.components.avatarColor
import cat.xlagunas.designsystem.components.initials

private const val INITIALS_SIZE_RATIO = 0.36f

/** The design system's avatar as a bitmap, for the large icon of a notification. */
internal fun callerAvatar(
    context: Context,
    name: String,
    username: String,
): Bitmap {
    val size = context.resources.getDimensionPixelSize(android.R.dimen.notification_large_icon_width)
    val bitmap = createBitmap(size, size)
    val canvas = Canvas(bitmap)
    val center = size / 2f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    paint.color = avatarColor(username).toArgb()
    canvas.drawCircle(center, center, center, paint)

    paint.color = Color.WHITE
    paint.textAlign = Paint.Align.CENTER
    paint.textSize = size * INITIALS_SIZE_RATIO
    paint.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    // drawText takes the baseline: shift it so the initials are centred vertically.
    canvas.drawText(initials(name, username), center, center - (paint.ascent() + paint.descent()) / 2f, paint)
    return bitmap
}
