package cat.xlagunas.conference.data

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotSameInstanceAs
import assertk.assertions.isSameInstanceAs
import cat.xlagunas.conference.domain.ConferenceMedia
import cat.xlagunas.conference.domain.LocalAudio
import cat.xlagunas.conference.domain.LocalVideo
import org.webrtc.VideoFrame
import org.webrtc.VideoSink
import kotlin.test.Test

class ConferenceMediaRenderingTest {
    private val media =
        ConferenceMedia(
            openLocalVideo = { FakeLocalVideo() },
            openLocalAudio = { FakeLocalAudio() },
            newRemoteSink = ::ProxyVideoSink,
        )

    @Test
    fun givenTwoPeersRendering_whenFramesArrive_thenEachReachesOnlyItsPeerTarget() {
        val firstTarget = RecordingSink()
        val secondTarget = RecordingSink()
        media.remoteSink("first").setTarget(firstTarget)
        media.remoteSink("second").setTarget(secondTarget)

        val frame = videoFrame()
        media.remoteSink("first").onFrame(frame)

        assertThat(firstTarget.frames).containsExactly(frame)
        assertThat(secondTarget.frames).isEmpty()
    }

    @Test
    fun givenAPeerThatLeft_whenItIsRemoved_thenItsSinkStopsRenderingAndOthersKeepTheirs() {
        val leavingTarget = RecordingSink()
        val stayingTarget = RecordingSink()
        val leavingSink = media.remoteSink("leaving").apply { setTarget(leavingTarget) }
        val stayingSink = media.remoteSink("staying").apply { setTarget(stayingTarget) }

        media.removePeer("leaving")
        leavingSink.onFrame(videoFrame())
        stayingSink.onFrame(videoFrame())

        assertThat(leavingTarget.frames).isEmpty()
        assertThat(stayingTarget.frames.size).isEqualTo(1)
        assertThat(media.remoteSink("leaving")).isNotSameInstanceAs(leavingSink)
        assertThat(media.remoteSink("staying")).isSameInstanceAs(stayingSink)
    }

    private fun videoFrame() = VideoFrame(FakeBuffer(), 0, 0L)

    private class FakeLocalVideo : LocalVideo {
        override fun setEnabled(enabled: Boolean) = Unit

        override fun switchCamera() = Unit

        override fun dispose() = Unit
    }

    private class FakeLocalAudio : LocalAudio {
        override fun setEnabled(enabled: Boolean) = Unit

        override fun dispose() = Unit
    }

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
