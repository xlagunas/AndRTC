package cat.xlagunas.conference.ui

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import cat.xlagunas.conference.domain.CallContact
import cat.xlagunas.conference.domain.CallTarget
import cat.xlagunas.conference.domain.MediaRequest
import cat.xlagunas.signaling.data.UserSession
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.http.FakeResponse
import cat.xlagunas.test.utils.http.ResponseGate
import cat.xlagunas.test.utils.http.disconnect
import cat.xlagunas.test.utils.http.heldBy
import cat.xlagunas.test.utils.http.httpError
import cat.xlagunas.test.utils.http.malformedJson
import cat.xlagunas.test.utils.http.ok
import kotlin.test.Test

/** The STUN and TURN servers of a call, from the backend to each peer connection. */
class ConferenceIceServersTest {
    private val rule = CoreTestRule()
    private val backend = FakeBackend()
    private val harness = ConferenceCoreHarness(backend, rule, loadIceServers = true)
    private val media = MediaRequest(audio = true, video = true)
    private val incoming = CallTarget.Incoming("room-9")
    private val outgoing = CallTarget.Outgoing(CallContact(10, "Jordi", "jordi"))

    private fun callTest(test: () -> Unit) =
        rule.wrap {
            backend.wrap {
                try {
                    test()
                } finally {
                    harness.close()
                }
            }
        }

    @Test
    fun givenIncomingCall_whenAPeerJoins_thenItsConnectionUsesTheServersOfTheBackend() =
        callTest {
            harness.givenLoggedInUser("token-123")
            backend.respondTo("GET", PATH, ok("call/ice_servers.json"))

            start(incoming)

            assertThat(backend.awaitRequest().header("Authorization")).isEqualTo("token-123")
            assertThat(harness.signaling.joinedRooms).containsExactly("room-9")
            assertPeerUsesTheBackendServers()
        }

    @Test
    fun givenOutgoingCall_whenAPeerJoins_thenItsConnectionUsesTheServersOfTheBackend() =
        callTest {
            backend.respondTo("GET", PATH, ok("call/ice_servers.json"))
            backend.respondTo("PUT", "/call/", ok("call/call_created.json"))

            start(outgoing)

            assertThat(harness.signaling.joinedRooms).containsExactly("room-1")
            assertPeerUsesTheBackendServers()
        }

    @Test
    fun givenServersStillLoading_whenIncomingCallStarts_thenTheRoomIsJoinedOnlyOnceTheyArrive() =
        callTest {
            val gate = ResponseGate()
            backend.respondTo("GET", PATH, ok("call/ice_servers.json").heldBy(gate))

            harness.negotiatingViewModel(incoming).onStart(media)
            backend.awaitRequest()
            assertThat(harness.signaling.joinedRooms).isEmpty()
            gate.release()
            backend.awaitIdle()

            assertThat(harness.signaling.joinedRooms).containsExactly("room-9")
        }

    @Test
    fun givenServersStillLoading_whenHungUp_thenNoRoomIsJoined() =
        callTest {
            val gate = ResponseGate()
            backend.respondTo("GET", PATH, ok("call/ice_servers.json").heldBy(gate))
            val viewModel = harness.negotiatingViewModel(incoming)

            viewModel.onStart(media)
            backend.awaitRequest()
            viewModel.hangUp()
            gate.release()
            backend.awaitIdle()

            assertThat(harness.signaling.joinedRooms).isEmpty()
        }

    @Test
    fun givenUnauthorized_whenStart_thenCallsWithoutServers() = assertCallsWithoutServers(httpError(401))

    @Test
    fun givenForbidden_whenStart_thenCallsWithoutServers() = assertCallsWithoutServers(httpError(403))

    @Test
    fun givenNotFound_whenStart_thenCallsWithoutServers() = assertCallsWithoutServers(httpError(404))

    @Test
    fun givenServerError_whenStart_thenCallsWithoutServers() = assertCallsWithoutServers(httpError(500))

    @Test
    fun givenDisconnect_whenStart_thenCallsWithoutServers() = assertCallsWithoutServers(disconnect())

    @Test
    fun givenMalformedBody_whenStart_thenCallsWithoutServers() = assertCallsWithoutServers(malformedJson())

    private fun assertCallsWithoutServers(response: FakeResponse) =
        callTest {
            backend.respondTo("GET", PATH, response)

            start(incoming)
            harness.signaling.newSession.receive(UserSession("joiner"))

            assertThat(harness.signaling.joinedRooms).containsExactly("room-9")
            assertThat(harness.engine.peer("joiner").iceServers).isEmpty()
        }

    private fun start(target: CallTarget) {
        harness.negotiatingViewModel(target).onStart(media)
        backend.awaitIdle()
    }

    private fun assertPeerUsesTheBackendServers() {
        harness.signaling.newSession.receive(UserSession("joiner"))

        val servers = harness.engine.peer("joiner").iceServers
        assertThat(servers.map { it.urls }).containsExactly(
            listOf("stun:turn.test:3478"),
            listOf("turn:turn.test:3478?transport=udp", "turn:turn.test:3478?transport=tcp"),
        )
        assertThat(servers.map { it.username }).containsExactly(null, "1798200000:42")
        assertThat(servers.map { it.credential }).containsExactly(null, "secret")
    }

    private companion object {
        const val PATH = "/call/ice-servers"
    }
}
