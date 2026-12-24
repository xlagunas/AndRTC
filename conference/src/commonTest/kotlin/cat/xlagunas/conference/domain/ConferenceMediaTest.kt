package cat.xlagunas.conference.domain

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotSameInstanceAs
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import kotlin.test.Test

class ConferenceMediaTest {
    private val openedVideos = mutableListOf<FakeLocalVideo>()
    private val openedAudios = mutableListOf<FakeLocalAudio>()
    private val media =
        ConferenceMedia(
            openLocalVideo = { FakeLocalVideo().also { openedVideos += it } },
            openLocalAudio = { FakeLocalAudio().also { openedAudios += it } },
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
        val withoutCamera =
            ConferenceMedia<FakeLocalVideo, FakeLocalAudio, FakeRemoteSink>(
                openLocalVideo = { null.also { attempts++ } },
                openLocalAudio = ::FakeLocalAudio,
                newRemoteSink = ::FakeRemoteSink,
            )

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

    @Test
    fun givenAudioRequested_whenPeersAskForTheLocalMedia_thenTheMicrophoneIsOpenedOnceAndSentToEveryPeer() {
        val forFirstPeer = media.localMedia(MediaRequest(audio = true, video = true))
        val forSecondPeer = media.localMedia(MediaRequest(audio = true, video = true))

        assertThat(openedAudios).containsExactly(forFirstPeer.audio)
        assertThat(forSecondPeer.audio).isSameInstanceAs(forFirstPeer.audio)
        assertThat(forSecondPeer.video).isSameInstanceAs(forFirstPeer.video)
    }

    @Test
    fun givenAudioNotRequested_whenAPeerAsksForTheLocalMedia_thenNoMicrophoneIsOpened() {
        assertThat(media.localMedia(MediaRequest(audio = false, video = true)).audio).isNull()
        assertThat(openedAudios).isEmpty()
    }

    @Test
    fun givenTheConferenceEnds_whenReleased_thenTheLocalAudioIsDisposedOnceAndNotReopened() {
        val audio = media.localAudio()

        media.release()
        media.release()

        assertThat(audio?.disposals).isEqualTo(1)
        assertThat(media.localAudio()).isNull()
    }

    @Test
    fun givenNothingOpened_whenTheOpenedMediaIsUsed_thenNothingIsOpenedAndBothAreNull() {
        var seen: LocalMedia<FakeLocalVideo, FakeLocalAudio>? = null

        media.withOpenedLocalMedia { seen = it }

        assertThat(seen).isEqualTo(LocalMedia<FakeLocalVideo, FakeLocalAudio>(video = null, audio = null))
        assertThat(openedVideos).isEmpty()
        assertThat(openedAudios).isEmpty()
    }

    @Test
    fun givenOpenedMedia_whenTheOpenedMediaIsUsed_thenTheSharedInstancesAreGiven() {
        val opened = media.localMedia(MediaRequest(audio = true, video = true))
        var seen: LocalMedia<FakeLocalVideo, FakeLocalAudio>? = null

        media.withOpenedLocalMedia { seen = it }

        assertThat(seen).isEqualTo(opened)
    }

    @Test
    fun givenReleasedMedia_whenTheOpenedMediaIsUsed_thenBothAreNull() {
        media.localMedia(MediaRequest(audio = true, video = true))
        media.release()
        var seen: LocalMedia<FakeLocalVideo, FakeLocalAudio>? = null

        media.withOpenedLocalMedia { seen = it }

        assertThat(seen).isEqualTo(LocalMedia<FakeLocalVideo, FakeLocalAudio>(video = null, audio = null))
    }

    private class FakeLocalAudio : LocalAudio {
        var disposals = 0

        override fun setEnabled(enabled: Boolean) = Unit

        override fun dispose() {
            disposals++
        }
    }

    private class FakeLocalVideo : LocalVideo {
        var disposals = 0

        override fun setEnabled(enabled: Boolean) = Unit

        override fun switchCamera() = Unit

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
