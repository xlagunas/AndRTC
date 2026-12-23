package cat.xlagunas.conference.data

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import cat.xlagunas.call.IceServer
import cat.xlagunas.conference.domain.MediaRequest
import cat.xlagunas.signaling.domain.IceCandidate
import cat.xlagunas.signaling.domain.Sdp
import cat.xlagunas.signaling.domain.SdpType
import kotlin.test.Test
import org.webrtc.IceCandidate as RtcIceCandidate
import org.webrtc.SessionDescription as RtcSessionDescription

class WebRtcMappersTest {
    @Test
    fun givenEachSdpType_whenMappedToWebRtcAndBack_thenItIsUnchanged() {
        SdpType.entries.forEach { type ->
            val sdp = Sdp(type, SDP)

            val rtc = sdp.toWebRtc()

            assertThat(rtc.type.name).isEqualTo(type.name)
            assertThat(rtc.description).isEqualTo(SDP)
            assertThat(rtc.toDomain()).isEqualTo(sdp)
        }
    }

    @Test
    fun givenAWebRtcSessionDescription_whenMapped_thenTypeAndDescriptionAreKept() {
        val rtc = RtcSessionDescription(RtcSessionDescription.Type.ANSWER, SDP)

        val sdp = rtc.toDomain()

        assertThat(sdp.type).isEqualTo(SdpType.ANSWER)
        assertThat(sdp.description).isEqualTo(SDP)
    }

    @Test
    fun givenAnIceCandidate_whenMappedToWebRtcAndBack_thenItIsUnchanged() {
        val candidate = IceCandidate("0", 0, CANDIDATE)

        assertThat(candidate.toWebRtc().toDomain()).isEqualTo(candidate)
    }

    @Test
    fun givenAWebRtcIceCandidate_whenMapped_thenSdpMidIndexAndSdpAreKept() {
        val candidate = RtcIceCandidate("audio", 2, CANDIDATE).toDomain()

        assertThat(candidate.sdpMid).isEqualTo("audio")
        assertThat(candidate.sdpMLineIndex).isEqualTo(2)
        assertThat(candidate.sdp).isEqualTo(CANDIDATE)
    }

    @Test
    fun givenNullSdpMid_whenMappedBothWays_thenItStaysNull() {
        val rtc = IceCandidate(null, 1, CANDIDATE).toWebRtc()

        assertThat(rtc.sdpMid).isNull()
        assertThat(rtc.toDomain().sdpMid).isNull()
    }

    @Test
    fun givenAudioAndVideo_whenMappedToConstraints_thenBothOfferKeysAreTrue() {
        val constraints = MediaRequest(audio = true, video = true).toMediaConstraints()

        assertThat(constraints.mandatory.map { it.key to it.value }).isEqualTo(
            listOf("offerToReceiveAudio" to "true", "offerToReceiveVideo" to "true"),
        )
    }

    @Test
    fun givenNoMedia_whenMappedToConstraints_thenBothOfferKeysAreFalse() {
        val constraints = MediaRequest(audio = false, video = false).toMediaConstraints()

        assertThat(constraints.mandatory.map { it.key to it.value }).isEqualTo(
            listOf("offerToReceiveAudio" to "false", "offerToReceiveVideo" to "false"),
        )
    }

    @Test
    fun givenOnlyAudio_whenMappedToConstraints_thenAudioIsTrueAndVideoIsFalse() {
        val constraints = MediaRequest(audio = true, video = false).toMediaConstraints()

        assertThat(constraints.mandatory.map { it.key to it.value }).isEqualTo(
            listOf("offerToReceiveAudio" to "true", "offerToReceiveVideo" to "false"),
        )
    }

    @Test
    fun givenATurnServer_whenMapped_thenUrlsAndCredentialsAreKept() {
        val urls = listOf("turn:turn.test:3478?transport=udp", "turn:turn.test:3478?transport=tcp")

        val rtc = IceServer(urls, "1798200000:42", "secret").toWebRtc()

        assertThat(rtc.urls).isEqualTo(urls)
        assertThat(rtc.username).isEqualTo("1798200000:42")
        assertThat(rtc.password).isEqualTo("secret")
    }

    @Test
    fun givenAStunServer_whenMapped_thenCredentialsAreEmpty() {
        val rtc = IceServer(listOf("stun:turn.test:3478")).toWebRtc()

        assertThat(rtc.username).isEqualTo("")
        assertThat(rtc.password).isEqualTo("")
    }

    private companion object {
        const val SDP = "v=0\r\no=- 1 2 IN IP4 127.0.0.1\r\na=group:BUNDLE 0\r\n"
        const val CANDIDATE = "candidate:1 1 udp 2122260223 192.168.1.2 54321 typ host"
    }
}
