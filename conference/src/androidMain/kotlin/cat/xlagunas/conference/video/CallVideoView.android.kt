package cat.xlagunas.conference.video

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer

/**
 * A [SurfaceViewRenderer] showing the video's sink, released when it leaves the composition. Compose
 * clipping does not apply to it.
 */
@Composable
internal actual fun CallVideoView(
    video: CallVideo,
    mediaOverlay: Boolean,
    modifier: Modifier,
) {
    val sink = (video as WebRtcCallVideo).sink
    AndroidView(
        factory = { context ->
            SurfaceViewRenderer(context).apply {
                init(video.eglContext, null)
                setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                setEnableHardwareScaler(true)
                setZOrderMediaOverlay(mediaOverlay)
            }
        },
        modifier = modifier,
        update = { renderer -> sink.setTarget(renderer) },
        onRelease = { renderer ->
            // A renderer that replaced this one may already be the target.
            sink.clearTarget(renderer)
            renderer.release()
        },
    )
}
