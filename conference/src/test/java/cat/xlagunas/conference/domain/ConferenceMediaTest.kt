package cat.xlagunas.conference.domain

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNotSameInstanceAs
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import org.junit.Test

class ConferenceMediaTest {
    private val openedVideos = mutableListOf<FakeLocalVideo>()
    private val media =
        ConferenceMedia(
            openLocalVideo = { FakeLocalVideo().also { openedVideos += it } },
            newRemoteSink = ::FakeRemoteSink,
        )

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
        val withoutCamera = ConferenceMedia<FakeLocalVideo, FakeRemoteSink>({ null.also { attempts++ } }, ::FakeRemoteSink)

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
    fun givenAPeerThatLeft_whenItIsRemoved_thenItsSinkIsDetachedOnce() {
        val leaving = media.remoteSink("leaving")
        val staying = media.remoteSink("staying")

        media.removePeer("leaving")
        media.removePeer("leaving")

        assertThat(leaving.detachments).isEqualTo(1)
        assertThat(staying.detachments).isEqualTo(0)
        assertThat(media.remoteSink("leaving")).isNotSameInstanceAs(leaving)
        assertThat(media.remoteSink("staying")).isSameInstanceAs(staying)
    }

    @Test
    fun givenTheConferenceEnds_whenReleased_thenTheLocalVideoIsDisposedOnceAndNotReopened() {
        val localVideo = media.localVideo()

        media.release()
        media.release()

        assertThat(localVideo?.disposals).isEqualTo(1)
        assertThat(media.localVideo()).isNull()
        assertThat(openedVideos.size).isEqualTo(1)
    }

    @Test
    fun givenTheConferenceEnds_whenReleased_thenEveryRemoteSinkIsDetached() {
        val first = media.remoteSink("first")
        val second = media.remoteSink("second")

        media.release()

        assertThat(first.detachments).isEqualTo(1)
        assertThat(second.detachments).isEqualTo(1)
    }

    private class FakeLocalVideo : LocalVideo {
        var disposals = 0

        override fun dispose() {
            disposals++
        }
    }

    private class FakeRemoteSink : RemoteVideoSink {
        var detachments = 0

        override fun detach() {
            detachments++
        }
    }
}
