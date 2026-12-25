package cat.xlagunas.e2e.backend

import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

private const val SIZE = 256

/** A PNG gradient of a colour that depends on [id], so no two pictures share a cache entry or look the same. */
internal fun contactPicture(id: Int): ByteArray {
    val image = BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_RGB)
    val hue = (id * 37 % 360) / 360f
    for (y in 0 until SIZE) {
        for (x in 0 until SIZE) {
            image.setRGB(x, y, Color.HSBtoRGB(hue, 0.4f + 0.4f * x / SIZE, 0.6f + 0.4f * y / SIZE))
        }
    }
    return ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray()
}
