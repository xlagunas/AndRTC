package cat.xlagunas.conference.data

import cat.xlagunas.conference.domain.RemoteVideoSink
import co.touchlab.kermit.Logger
import org.webrtc.VideoFrame
import org.webrtc.VideoSink

private val log = Logger.withTag("ProxyVideoSink")

class ProxyVideoSink : VideoSink, RemoteVideoSink {
    private var target: VideoSink? = null

    @Synchronized
    override fun onFrame(frame: VideoFrame) {
        if (target == null) {
            log.d("Dropping frame in proxy because target is null.")
            return
        }

        target?.onFrame(frame)
    }

    @Synchronized
    fun setTarget(target: VideoSink?) {
        this.target = target
    }

    /** Stops rendering to [expected] unless another target replaced it already. */
    @Synchronized
    fun clearTarget(expected: VideoSink) {
        if (target === expected) target = null
    }

    override fun detach() = setTarget(null)
}
