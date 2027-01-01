package cat.xlagunas.conference.video

import cat.xlagunas.conference.data.ProxyVideoSink
import cat.xlagunas.conference.data.RemoteVideo
import org.webrtc.EglBase

/** The video that arrives at [sink]. Two of them are equal when they show the same sink. */
data class WebRtcCallVideo(
    internal val sink: ProxyVideoSink,
    internal val eglContext: EglBase.Context,
) : RemoteVideo {
    override fun detach() = sink.detach()
}
