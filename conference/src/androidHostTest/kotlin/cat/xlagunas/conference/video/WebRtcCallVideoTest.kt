package cat.xlagunas.conference.video

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEqualTo
import cat.xlagunas.conference.data.ProxyVideoSink
import org.webrtc.EglBase
import kotlin.test.Test

class WebRtcCallVideoTest {
    private val eglContext = EglBase.Context { 0L }

    /** The screen state holds the videos, so the same sink must not look like a new video. */
    @Test
    fun givenTwoVideos_whenCompared_thenEqualOnlyWithTheSameSink() {
        val sink = ProxyVideoSink()

        assertThat(WebRtcCallVideo(sink, eglContext)).isEqualTo(WebRtcCallVideo(sink, eglContext))
        assertThat(WebRtcCallVideo(sink, eglContext)).isNotEqualTo(WebRtcCallVideo(ProxyVideoSink(), eglContext))
    }
}
