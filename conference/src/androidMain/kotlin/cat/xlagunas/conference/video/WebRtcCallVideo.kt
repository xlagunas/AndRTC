package cat.xlagunas.conference.video

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import cat.xlagunas.conference.data.ProxyVideoSink
import cat.xlagunas.conference.data.RemoteVideo
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer

/** The video that arrives at [sink]. Two of them are equal when they show the same sink. */
data class WebRtcCallVideo(
    internal val sink: ProxyVideoSink,
    private val eglContext: EglBase.Context,
) : RemoteVideo {
    override fun detach() = sink.detach()

    /**
     * A [SurfaceViewRenderer] showing [sink], released when it leaves the composition. Compose
     * clipping does not apply to it.
     */
    @Composable
    override fun Render(
        mediaOverlay: Boolean,
        modifier: Modifier,
    ) {
        AndroidView(
            factory = { context ->
                SurfaceViewRenderer(context).apply {
                    init(eglContext, null)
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
}
