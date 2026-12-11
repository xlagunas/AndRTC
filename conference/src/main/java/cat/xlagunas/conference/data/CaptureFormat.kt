package cat.xlagunas.conference.data

import org.webrtc.CameraEnumerationAndroid
import kotlin.math.abs

/** A camera capture size and frame rate. */
data class CaptureSize(val width: Int, val height: Int, val fps: Int)

/**
 * Picks the [supported] size closest to [target] (smallest `|w−tw| + |h−th|`, the larger area on a
 * tie), capped at the target frame rate. Null when nothing is supported; the caller then falls
 * back to [target].
 */
internal fun closestCaptureFormat(
    supported: List<CaptureSize>,
    target: CaptureSize,
): CaptureSize? {
    val best =
        supported.minWithOrNull(
            compareBy<CaptureSize> { abs(it.width - target.width) + abs(it.height - target.height) }
                .thenByDescending { it.width * it.height },
        ) ?: return null
    return best.copy(fps = minOf(target.fps, best.fps))
}

/** Maps a WebRTC capture format; its frame rate range is in frames per 1000 seconds. */
internal fun CameraEnumerationAndroid.CaptureFormat.toCaptureSize(): CaptureSize = CaptureSize(width, height, framerate.max / 1000)
