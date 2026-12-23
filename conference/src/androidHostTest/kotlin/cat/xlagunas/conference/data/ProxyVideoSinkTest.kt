package cat.xlagunas.conference.data

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import org.webrtc.VideoFrame
import org.webrtc.VideoSink
import kotlin.test.Test

class ProxyVideoSinkTest {
    private val sink = ProxyVideoSink()

    @Test
    fun givenAReplacedTarget_whenTheOldOneIsCleared_thenFramesKeepReachingTheNewOne() {
        val old = RecordingSink()
        val new = RecordingSink()
        sink.setTarget(old)
        sink.setTarget(new)

        sink.clearTarget(old)
        val frame = videoFrame()
        sink.onFrame(frame)

        assertThat(new.frames).containsExactly(frame)
        assertThat(old.frames).isEmpty()
    }

    @Test
    fun givenTheCurrentTarget_whenItIsCleared_thenFramesAreDropped() {
        val target = RecordingSink()
        sink.setTarget(target)

        sink.clearTarget(target)
        sink.onFrame(videoFrame())

        assertThat(target.frames).isEmpty()
    }

    private fun videoFrame() = VideoFrame(FakeBuffer(), 0, 0L)

    private class RecordingSink : VideoSink {
        val frames = mutableListOf<VideoFrame>()

        override fun onFrame(frame: VideoFrame) {
            frames += frame
        }
    }

    private class FakeBuffer : VideoFrame.Buffer {
        override fun getWidth() = 1

        override fun getHeight() = 1

        override fun toI420(): VideoFrame.I420Buffer? = null

        override fun retain() = Unit

        override fun release() = Unit

        override fun cropAndScale(
            cropX: Int,
            cropY: Int,
            cropWidth: Int,
            cropHeight: Int,
            scaleWidth: Int,
            scaleHeight: Int,
        ): VideoFrame.Buffer = this
    }
}
