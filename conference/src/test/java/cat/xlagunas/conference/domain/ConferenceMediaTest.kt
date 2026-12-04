package cat.xlagunas.conference.domain

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotSameInstanceAs
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import org.junit.Test
import org.webrtc.VideoFrame
import org.webrtc.VideoSink

class ConferenceMediaTest {
    private val openedVideos = mutableListOf<FakeLocalVideo>()
    private val media =
        ConferenceMedia {
            FakeLocalVideo().also { openedVideos += it }
        }

    @Test
    fun givenSeveralPeers_whenEachAsksForTheLocalVideo_thenTheCameraIsOpenedOnceAndShared() {
        val first = media.localVideo()
        val second = media.localVideo()
        val third = media.localVideo()

        assertThat(openedVideos).containsExactly(first)
        assertThat(second).isSameInstanceAs(first)
        assertThat(third).isSameInstanceAs(first)
    }

    @Test
    fun givenNoCamera_whenPeersAskForTheLocalVideo_thenItIsNullAndNotOpenedAgain() {
        var attempts = 0
        val withoutCamera = ConferenceMedia<FakeLocalVideo> { null.also { attempts++ } }

        assertThat(withoutCamera.localVideo()).isNull()
        assertThat(withoutCamera.localVideo()).isNull()
        assertThat(attempts).isEqualTo(1)
    }

    @Test
    fun givenTwoPeers_whenTheirRemoteSinksAreRequested_thenEachPeerHasItsOwnSink() {
        val first = media.remoteSink("first")
        val second = media.remoteSink("second")

        assertThat(second).isNotSameInstanceAs(first)
        assertThat(media.remoteSink("first")).isSameInstanceAs(first)
    }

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

    @Test
    fun givenTheConferenceEnds_whenReleased_thenTheLocalVideoIsDisposedOnceAndNotReopened() {
        val target = RecordingSink()
        val sink = media.remoteSink("peer").apply { setTarget(target) }
        val localVideo = media.localVideo()

        media.release()
        media.release()
        sink.onFrame(videoFrame())

        assertThat(localVideo?.disposals).isEqualTo(1)
        assertThat(target.frames).isEmpty()
        assertThat(media.localVideo()).isNull()
        assertThat(openedVideos.size).isEqualTo(1)
    }

    private fun videoFrame() = VideoFrame(FakeBuffer(), 0, 0L)

    private class FakeLocalVideo : LocalVideo {
        var disposals = 0

        override fun dispose() {
            disposals++
        }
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
