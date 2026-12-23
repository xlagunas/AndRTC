package cat.xlagunas.signaling

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import cat.xlagunas.signaling.TestUtils.fakeAnswerSessionMessage
import cat.xlagunas.signaling.TestUtils.fakeIceCandidateMessage
import cat.xlagunas.signaling.TestUtils.fakeOfferSessionMessage
import cat.xlagunas.signaling.data.MessageDto
import cat.xlagunas.signaling.data.UserSession
import cat.xlagunas.signaling.data.mapper.MessageMapper
import cat.xlagunas.signaling.data.mapper.SessionMapper
import cat.xlagunas.signaling.domain.Message
import cat.xlagunas.signaling.domain.MessageType
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlin.test.Test

class RoomSignalingTest {
    private val mapper = MessageMapper(TestUtils.json)
    private val connection = FakeSignalingConnection()
    private val signaling = RoomSignaling(mapper, SessionMapper(TestUtils.json), connection)

    @Test
    fun givenAListener_whenAUserJoins_thenItsSessionIsReceived() =
        runTest {
            signaling.onNewSession().test {
                connection.receive("NEW_USER", "1234")

                assertThat(awaitItem()).isEqualTo(UserSession("1234"))
            }
        }

    @Test
    fun givenAnOfferListener_whenEveryMessageTypeArrives_thenOnlyTheOfferIsReceived() =
        runTest {
            signaling.onReceiveOffer().test {
                receiveOneOfEach()

                assertThat(awaitItem()).isEqualTo(fakeOfferSessionMessage())
                expectNoEvents()
            }
        }

    @Test
    fun givenAnAnswerListener_whenEveryMessageTypeArrives_thenOnlyTheAnswerIsReceived() =
        runTest {
            signaling.onReceiveAnswer().test {
                receiveOneOfEach()

                assertThat(awaitItem()).isEqualTo(fakeAnswerSessionMessage())
                expectNoEvents()
            }
        }

    @Test
    fun givenAnIceCandidateListener_whenEveryMessageTypeArrives_thenOnlyTheCandidateIsReceived() =
        runTest {
            signaling.onReceiveIceCandidate().test {
                receiveOneOfEach()

                assertThat(awaitItem()).isEqualTo(fakeIceCandidateMessage())
                expectNoEvents()
            }
        }

    @Test
    fun givenAListener_whenItStopsCollecting_thenItIsRemovedFromTheSocket() =
        runTest {
            signaling.onReceiveOffer().test {
                assertThat(connection.listenerCount).isEqualTo(1)
                cancelAndIgnoreRemainingEvents()
            }

            assertThat(connection.listenerCount).isEqualTo(0)
        }

    @Test
    fun givenAConnectedSocket_whenJoining_thenTheRoomIsJoinedAtOnce() {
        connection.connected("a")

        signaling.joinConference("room")

        assertThat(connection.sentData("JOIN_ROOM")).containsExactly("room")
    }

    @Test
    fun givenASocketStillConnecting_whenJoining_thenTheRoomIsJoinedOnceWhenItConnects() {
        signaling.joinConference("room")
        assertThat(connection.sent).isEmpty()

        connection.connected("a")

        assertThat(connection.sentData("JOIN_ROOM")).containsExactly("room")
    }

    @Test
    fun givenAPendingRoom_whenDisconnected_thenItIsNotJoinedLater() {
        signaling.joinConference("room")

        signaling.disconnect()
        connection.connected("a")

        assertThat(connection.sent).isEmpty()
    }

    @Test
    fun givenAJoinedRoom_whenTheSocketReconnects_thenItIsReportedAndTheRoomIsNotRejoinedByItself() =
        runTest {
            signaling.onReconnected().test {
                signaling.joinConference("room")
                connection.connected("a")
                expectNoEvents()

                connection.connectionLost()
                connection.connected("b")

                awaitItem()
                assertThat(connection.sentData("JOIN_ROOM")).containsExactly("room")
            }
        }

    @Test
    fun givenNoRoomJoined_whenTheSocketReconnects_thenNothingIsReported() =
        runTest {
            signaling.onReconnected().test {
                connection.connected("a")
                connection.connectionLost()
                connection.connected("b")

                expectNoEvents()
            }
        }

    /** The peers of the call know this client by the id it joined with. */
    @Test
    fun givenAReconnectionWithoutRejoining_whenSending_thenTheSenderIsTheIdItJoinedWith() {
        connection.connected("a")
        signaling.joinConference("room")
        connection.connectionLost()
        connection.connected("b")

        signaling.sendIceCandidate(fakeIceCandidateMessage())

        assertThat(sentMessages().map { it.localId }).containsExactly("a")
    }

    @Test
    fun givenARejoinAfterAReconnection_whenSending_thenTheSenderIsTheNewId() {
        connection.connected("a")
        signaling.joinConference("room")
        connection.connectionLost()
        connection.connected("b")
        signaling.joinConference("room")

        signaling.sendOffer(fakeOfferSessionMessage())

        assertThat(connection.sentData("JOIN_ROOM")).containsExactly("room", "room")
        val sent = sentMessages().single()
        assertThat(sent.localId).isEqualTo("b")
        assertThat(mapper.convertMessageDto(TestUtils.json.encodeToString(sent)).receiver).isEqualTo(UserSession("b"))
    }

    @Test
    fun givenASocketThatNeverConnected_whenSending_thenTheMessageIsDropped() {
        signaling.sendOffer(fakeOfferSessionMessage())

        assertThat(connection.sent).isEmpty()
    }

    private fun sentMessages(): List<MessageDto> =
        connection.sentData(
            "DIRECT_MESSAGE",
        ).map { TestUtils.json.decodeFromString<MessageDto>(it) }

    private fun receiveOneOfEach() {
        receive(MessageType.ANSWER, fakeAnswerSessionMessage())
        receive(MessageType.OFFER, fakeOfferSessionMessage())
        receive(MessageType.ICE_CANDIDATE, fakeIceCandidateMessage())
    }

    private fun receive(
        type: MessageType,
        message: Message,
    ) {
        val dto = MessageDto(message.receiver.getId(), "local", type, mapper.serializeMessage(message))
        connection.receive("DIRECT_MESSAGE", mapper.serializeMessageDto(dto))
    }
}
