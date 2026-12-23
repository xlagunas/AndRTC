package cat.xlagunas.signaling.data

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEqualTo
import cat.xlagunas.signaling.TestUtils.json
import cat.xlagunas.signaling.domain.AnswerMessage
import cat.xlagunas.signaling.domain.IceCandidate
import cat.xlagunas.signaling.domain.IceCandidateMessage
import cat.xlagunas.signaling.domain.OfferMessage
import cat.xlagunas.signaling.domain.Sdp
import cat.xlagunas.signaling.domain.SdpType
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlin.test.Test

class MessagePayloadDtoTest {
    private val local = UserSession("local")

    @Test
    fun givenAnOfferDto_whenEncoded_thenItMatchesTheWireJson() {
        val msg = OfferMessage(local, Sdp(SdpType.OFFER, "v=0\r\no=- 1"))

        assertThat(json.encodeToString(msg.toDto())).isEqualTo(
            """{"receiver":{"id":"local"},"offer":{"type":"OFFER","description":"v=0\r\no=- 1"}}""",
        )
    }

    @Test
    fun givenAnAnswerDto_whenEncoded_thenItMatchesTheWireJson() {
        val msg = AnswerMessage(local, Sdp(SdpType.ANSWER, "v=0\r\no=- 1"))

        assertThat(json.encodeToString(msg.toDto())).isEqualTo(
            """{"receiver":{"id":"local"},"answer":{"type":"ANSWER","description":"v=0\r\no=- 1"}}""",
        )
    }

    @Test
    fun givenAnIceDtoWithNullSdpMid_whenEncoded_thenSdpMidIsOmitted() {
        val msg = IceCandidateMessage(local, IceCandidate(null, 2, "c"))

        assertThat(json.encodeToString(msg.toDto())).isEqualTo(
            """{"receiver":{"id":"local"},"iceCandidate":{"sdpMLineIndex":2,"sdp":"c"}}""",
        )
    }

    @Test
    fun givenAnIceDtoWithSdpMid_whenEncoded_thenFieldsAreInWireOrder() {
        val msg = IceCandidateMessage(local, IceCandidate("0", 0, "c"))

        assertThat(json.encodeToString(msg.toDto())).isEqualTo(
            """{"receiver":{"id":"local"},"iceCandidate":{"sdpMid":"0","sdpMLineIndex":0,"sdp":"c"}}""",
        )
    }

    @Test
    fun givenEverySdpType_whenRoundTripped_thenTheNameIsPreserved() {
        SdpType.entries.forEach { type ->
            val msg = OfferMessage(local, Sdp(type, "d"))

            val encoded = json.encodeToString(msg.toDto())

            assertThat(encoded).contains("\"type\":\"${type.name}\"")
            assertThat(json.decodeFromString<OfferMessageDto>(encoded).toDomain()).isEqualTo(msg)
        }
    }

    @Test
    fun givenLegacyIceJsonWithExtraFields_whenDecoded_thenExtrasAreIgnored() {
        val raw =
            """{"receiver":{"id":"local"},"iceCandidate":{"sdpMid":"0","sdpMLineIndex":1,""" +
                """"sdp":"c","serverUrl":"stun:x","adapterType":"WIFI"}}"""

        val decoded = json.decodeFromString<IceCandidateMessageDto>(raw).toDomain()

        assertThat(decoded).isEqualTo(IceCandidateMessage(local, IceCandidate("0", 1, "c")))
    }

    @Test
    fun givenIceJsonWithoutSdpMLineIndex_whenDecoded_thenItIsZero() {
        val raw = """{"receiver":{"id":"local"},"iceCandidate":{"sdpMid":"0","sdp":"c"}}"""

        val decoded = json.decodeFromString<IceCandidateMessageDto>(raw).toDomain()

        assertThat(decoded.iceCandidate.sdpMLineIndex).isEqualTo(0)
    }

    @Test
    fun givenAnOfferJsonWithUnknownKey_whenDecoded_thenItParses() {
        val raw = """{"receiver":{"id":"local"},"offer":{"type":"OFFER","description":"d"},"extra":1}"""

        val decoded = json.decodeFromString<OfferMessageDto>(raw).toDomain()

        assertThat(decoded).isEqualTo(OfferMessage(local, Sdp(SdpType.OFFER, "d")))
    }

    @Test
    fun givenAnAnswerAndIceMessage_whenRoundTripped_thenDomainEqualsOriginal() {
        val answer = AnswerMessage(local, Sdp(SdpType.PRANSWER, "a"))
        val ice = IceCandidateMessage(local, IceCandidate(null, 3, "c"))

        assertThat(json.decodeFromString<AnswerMessageDto>(json.encodeToString(answer.toDto())).toDomain())
            .isEqualTo(answer)
        assertThat(json.decodeFromString<IceCandidateMessageDto>(json.encodeToString(ice.toDto())).toDomain())
            .isEqualTo(ice)
    }
}
