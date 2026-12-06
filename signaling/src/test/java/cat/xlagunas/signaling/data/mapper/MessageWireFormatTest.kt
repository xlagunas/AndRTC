package cat.xlagunas.signaling.data.mapper

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.doesNotContain
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import cat.xlagunas.signaling.controller.SocketIOController
import cat.xlagunas.signaling.data.MessageDto
import cat.xlagunas.signaling.data.SessionAdapter
import cat.xlagunas.signaling.data.SocketIOEmitterProvider
import cat.xlagunas.signaling.data.UserSession
import cat.xlagunas.signaling.domain.AnswerMessage
import cat.xlagunas.signaling.domain.IceCandidate
import cat.xlagunas.signaling.domain.IceCandidateMessage
import cat.xlagunas.signaling.domain.Message
import cat.xlagunas.signaling.domain.MessageType
import cat.xlagunas.signaling.domain.OfferMessage
import cat.xlagunas.signaling.domain.Sdp
import cat.xlagunas.signaling.domain.SdpType
import cat.xlagunas.signaling.domain.Session
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import io.socket.emitter.Emitter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * Pins the JSON that goes over the wire (the `data` string of the outer [MessageDto]) so the
 * domain types can change without breaking compatibility with other clients.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MessageWireFormatTest {
    private val gson: Gson =
        GsonBuilder().registerTypeAdapter(Session::class.java, SessionAdapter()).create()
    private val emitter = RecordingEmitterProvider()
    private val controller = SocketIOController(MessageMapper(gson), SessionMapper(gson), emitter)

    @Test
    fun givenAnOffer_whenSent_thenTheDataJsonIsUnchanged() {
        val offer = Sdp(SdpType.OFFER, SDP)

        controller.sendMessage(OfferMessage(UserSession("remote"), offer))

        assertThat(sentData(MessageType.OFFER)).isEqualTo(OFFER_DATA)
    }

    @Test
    fun givenAnAnswer_whenSent_thenTheDataJsonIsUnchanged() {
        val answer = Sdp(SdpType.ANSWER, SDP)

        controller.sendMessage(AnswerMessage(UserSession("remote"), answer))

        assertThat(sentData(MessageType.ANSWER)).isEqualTo(ANSWER_DATA)
    }

    @Test
    fun givenAnIceCandidate_whenSent_thenTheDataJsonIsUnchanged() {
        controller.sendMessage(IceCandidateMessage(UserSession("remote"), IceCandidate("0", 0, CANDIDATE)))

        val data = sentData(MessageType.ICE_CANDIDATE)
        assertThat(data).contains("\"sdpMid\":\"0\"")
        assertThat(data).contains("\"sdpMLineIndex\":0")
        assertThat(data).contains("\"sdp\":\"$CANDIDATE\"")
        // Full string is pinned in ICE_DATA; the legacy serverUrl/adapterType fields are no longer sent.
        assertThat(data).isEqualTo(ICE_DATA)
    }

    @Test
    fun givenOfferAnswerAndIceJson_whenReceived_thenTheyParseToMessages() =
        runTest(UnconfinedTestDispatcher()) {
            val received = mutableListOf<Message>()
            val job = launch { controller.observeDirectMessages().collect { received.add(it) } }

            emitter.receive(outer(MessageType.OFFER, OFFER_DATA))
            emitter.receive(outer(MessageType.ANSWER, ANSWER_DATA))
            emitter.receive(outer(MessageType.ICE_CANDIDATE, ICE_DATA))
            job.cancel()

            assertThat(received.size).isEqualTo(3)
            val offer = received[0]
            assertThat(offer).isInstanceOf(OfferMessage::class)
            assertThat((offer as OfferMessage).offer.type).isEqualTo(SdpType.OFFER)
            assertThat(offer.offer.description).isEqualTo(SDP)
            val answer = received[1]
            assertThat(answer).isInstanceOf(AnswerMessage::class)
            assertThat((answer as AnswerMessage).answer.type).isEqualTo(SdpType.ANSWER)
            assertThat(answer.answer.description).isEqualTo(SDP)
            val ice = received[2]
            assertThat(ice).isInstanceOf(IceCandidateMessage::class)
            assertIceCore((ice as IceCandidateMessage).iceCandidate)
        }

    @Test
    fun givenLegacyIceCandidateJson_whenReceived_thenItParses() =
        runTest(UnconfinedTestDispatcher()) {
            val received = mutableListOf<Message>()
            val job = launch { controller.observeDirectMessages().collect { received.add(it) } }

            emitter.receive(outer(MessageType.ICE_CANDIDATE, LEGACY_ICE_DATA))
            job.cancel()

            assertThat(received.size).isEqualTo(1)
            assertIceCore((received[0] as IceCandidateMessage).iceCandidate)
        }

    @Test
    fun givenAnIceCandidate_whenSent_thenTheOuterMessageHasFromToTypeDataInOrder() {
        controller.sendMessage(IceCandidateMessage(UserSession("remote"), IceCandidate("0", 0, CANDIDATE)))

        assertThat(emitter.sent.single()).isEqualTo(
            "{\"from\":\"local\",\"to\":\"remote\",\"type\":\"ICE_CANDIDATE\",\"data\":" +
                quote(ICE_DATA) + "}",
        )
    }

    @Test
    fun givenAnIceCandidateWithoutSdpMid_whenSent_thenSdpMidIsOmitted() {
        controller.sendMessage(IceCandidateMessage(UserSession("remote"), IceCandidate(null, 2, CANDIDATE)))

        val data = sentData(MessageType.ICE_CANDIDATE)
        assertThat(data).isEqualTo(
            "{\"receiver\":{\"id\":\"local\"},\"iceCandidate\":{\"sdpMLineIndex\":2,\"sdp\":\"$CANDIDATE\"}}",
        )
        assertThat(data).doesNotContain("sdpMid")
    }

    @Test
    fun givenPranswerSdp_whenSent_thenTheTypeNameIsOnTheWire() {
        controller.sendMessage(OfferMessage(UserSession("remote"), Sdp(SdpType.PRANSWER, "x")))

        assertThat(sentData(MessageType.OFFER)).contains("\"type\":\"PRANSWER\"")
    }

    @Test
    fun givenRollbackSdp_whenSent_thenTheTypeNameIsOnTheWire() {
        controller.sendMessage(OfferMessage(UserSession("remote"), Sdp(SdpType.ROLLBACK, "x")))

        assertThat(sentData(MessageType.OFFER)).contains("\"type\":\"ROLLBACK\"")
    }

    @Test
    fun givenAnOuterMessageLiteralWithAnExtraField_whenReceived_thenItParses() =
        runTest(UnconfinedTestDispatcher()) {
            val received = mutableListOf<Message>()
            val job = launch { controller.observeDirectMessages().collect { received.add(it) } }

            emitter.receive(
                "{\"from\":\"remote\",\"to\":\"local\",\"type\":\"ICE_CANDIDATE\",\"extra\":1,\"data\":" +
                    quote(ICE_DATA) + "}",
            )
            job.cancel()

            assertThat(received.size).isEqualTo(1)
            assertThat(received[0]).isInstanceOf(IceCandidateMessage::class)
            assertIceCore((received[0] as IceCandidateMessage).iceCandidate)
        }

    @Test
    fun givenAPranswerOffer_whenReceived_thenTheSdpTypeParses() =
        runTest(UnconfinedTestDispatcher()) {
            val received = mutableListOf<Message>()
            val job = launch { controller.observeDirectMessages().collect { received.add(it) } }

            emitter.receive(
                outer(
                    MessageType.OFFER,
                    "{\"receiver\":{\"id\":\"local\"},\"offer\":{\"type\":\"PRANSWER\",\"description\":\"x\"}}",
                ),
            )
            job.cancel()

            assertThat(received.size).isEqualTo(1)
            assertThat((received[0] as OfferMessage).offer.type).isEqualTo(SdpType.PRANSWER)
        }

    @Test
    fun givenMalformedOuterJson_whenReceived_thenTheFlowFails() {
        assertFailure { MessageMapper(gson).convertMessageDto("{") }
    }

    @Test
    fun givenASession_whenSerialized_thenItIsAnObjectWithAnId() {
        assertThat(SessionMapper(gson).serializeSession(UserSession("abc"))).isEqualTo("{\"id\":\"abc\"}")
    }

    @Test
    fun givenARawSessionId_whenConverted_thenItIsTheSessionId() {
        assertThat(SessionMapper(gson).convertSession("abc").getId()).isEqualTo("abc")
    }

    private fun quote(s: String): String = '"' + s.replace("\\", "\\\\").replace("\"", "\\\"") + '"'

    private fun assertIceCore(candidate: IceCandidate) {
        assertThat(candidate.sdpMid).isEqualTo("0")
        assertThat(candidate.sdpMLineIndex).isEqualTo(0)
        assertThat(candidate.sdp).isEqualTo(CANDIDATE)
    }

    private fun outer(
        type: MessageType,
        data: String,
    ): String = gson.toJson(MessageDto("remote", "local", type, data))

    private fun sentData(expectedType: MessageType): String {
        val dto = gson.fromJson(emitter.sent.single(), MessageDto::class.java)
        assertThat(dto.type).isEqualTo(expectedType)
        return dto.data
    }

    private class RecordingEmitterProvider : SocketIOEmitterProvider {
        private val emitter = Emitter()
        val sent = mutableListOf<String>()

        init {
            emitter.on("DIRECT_MESSAGE") { args ->
                if (!receiving) sent.add(args.first() as String)
            }
        }

        private var receiving = false

        fun receive(json: String) {
            receiving = true
            emitter.emit("DIRECT_MESSAGE", json)
            receiving = false
        }

        override fun getEmitter(): Emitter = emitter

        override fun getId(): String = "local"
    }

    private companion object {
        const val SDP = "v=0\r\no=- 1 2 IN IP4 127.0.0.1\r\na=group:BUNDLE 0\r\n"
        const val CANDIDATE = "candidate:1 1 udp 2122260223 192.168.1.2 54321 typ host"
        const val OFFER_DATA =
            "{\"receiver\":{\"id\":\"local\"},\"offer\":{\"type\":\"OFFER\",\"description\":\"" +
                "v\\u003d0\\r\\no\\u003d- 1 2 IN IP4 127.0.0.1\\r\\na\\u003dgroup:BUNDLE 0\\r\\n\"}}"
        const val ANSWER_DATA =
            "{\"receiver\":{\"id\":\"local\"},\"answer\":{\"type\":\"ANSWER\",\"description\":\"" +
                "v\\u003d0\\r\\no\\u003d- 1 2 IN IP4 127.0.0.1\\r\\na\\u003dgroup:BUNDLE 0\\r\\n\"}}"
        const val ICE_DATA =
            "{\"receiver\":{\"id\":\"local\"},\"iceCandidate\":{\"sdpMid\":\"0\",\"sdpMLineIndex\":0," +
                "\"sdp\":\"candidate:1 1 udp 2122260223 192.168.1.2 54321 typ host\"}}"

        // Older clients still send serverUrl/adapterType; they must keep parsing.
        const val LEGACY_ICE_DATA =
            "{\"receiver\":{\"id\":\"local\"},\"iceCandidate\":{\"sdpMid\":\"0\",\"sdpMLineIndex\":0," +
                "\"sdp\":\"candidate:1 1 udp 2122260223 192.168.1.2 54321 typ host\"," +
                "\"serverUrl\":\"\",\"adapterType\":\"UNKNOWN\"}}"
    }
}
