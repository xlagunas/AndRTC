package cat.xlagunas.conference.di

import androidx.lifecycle.viewModelScope
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import assertk.assertions.isNotSameInstanceAs
import cat.xlagunas.call.CallApi
import cat.xlagunas.call.CallConverter
import cat.xlagunas.call.CallRepositoryImpl
import cat.xlagunas.call.IceServerRepositoryImpl
import cat.xlagunas.conference.ConferenceSettings
import cat.xlagunas.conference.data.PeerEngine
import cat.xlagunas.conference.domain.CallContact
import cat.xlagunas.conference.domain.CallPhase
import cat.xlagunas.conference.domain.CallTarget
import cat.xlagunas.conference.domain.MediaRequest
import cat.xlagunas.conference.ui.ConferenceViewModel
import cat.xlagunas.conference.ui.FakePeerEngine
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.signaling.SignalingConnection
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.http.ok
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

/** The real graph of a call on iOS: only HTTP and what Swift brings are fakes. */
class IosConferenceGraphTest {
    private val rule = CoreTestRule()
    private val backend = FakeBackend()
    private val native = FakeNativeCalls()
    private val jordi = CallTarget.Outgoing(CallContact(10, "Jordi", "jordi"))

    private fun graphTest(test: suspend () -> Unit) = rule.wrap { backend.wrap { runTest { test() } } }

    private fun viewModel(): ConferenceViewModel {
        val api = CallApi(HttpClientFactory.ktorClient(backend.engine, backend.url))
        val dependencies =
            object : IosConferenceDependencies {
                override fun callRepository() = CallRepositoryImpl(api, CallConverter())

                override fun iceServerRepository() = IceServerRepositoryImpl(api)

                override fun coroutineDispatchers() = rule.dispatchers
            }
        return createGraphFactory<IosConferenceGraph.Factory>()
            .create(dependencies, jordi, ConferenceSettings("https://signaling.test"), native)
            .viewModel
    }

    @Test
    fun givenOutgoingCall_whenStarted_thenCreatesItAndJoinsItsRoom() =
        graphTest {
            backend.respondTo("GET", "/call/ice-servers", ok("call/ice_servers.json"))
            backend.respondTo("PUT", "/call/", ok("call/call_created.json"))
            val viewModel = viewModel()

            viewModel.state.test {
                assertThat(awaitItem().phase).isEqualTo(CallPhase.Creating)
                viewModel.onStart(MediaRequest(audio = true, video = true))
                assertThat(awaitItem().phase).isEqualTo(CallPhase.Ringing)
            }

            backend.awaitIdle()
            assertThat(backend.requests.map { "${it.method} ${it.path}" })
                .containsExactly("GET /call/ice-servers", "PUT /call/")
            assertThat(native.connections.single().emitted).containsExactly("JOIN_ROOM" to "room-1")
            assertThat(native.engines.single().cameraOpenings).isEqualTo(1)
            viewModel.viewModelScope.cancel()
        }

    @Test
    fun givenTwoCalls_whenCreated_thenEachHasItsOwnEngineAndConnection() =
        graphTest {
            val first = viewModel()
            val second = viewModel()

            assertThat(second).isNotSameInstanceAs(first)
            assertThat(native.engines).hasSize(2)
            assertThat(native.connections).hasSize(2)
        }

    @Test
    fun givenConnectionUrl_whenCallCreated_thenItIsTheOneInSettings() =
        graphTest {
            viewModel()

            assertThat(native.urls).containsExactly("https://signaling.test")
        }
}

class FakeNativeCalls : NativeCalls {
    val engines = mutableListOf<FakePeerEngine>()
    val connections = mutableListOf<FakeConnection>()
    val urls = mutableListOf<String>()

    override fun peerEngine(): PeerEngine = FakePeerEngine().also { engines += it }

    override fun signalingConnection(url: String): SignalingConnection {
        urls += url
        return FakeConnection().also { connections += it }
    }
}

/** Always connected. */
class FakeConnection : SignalingConnection {
    val emitted = mutableListOf<Pair<String, String>>()
    override val id = "me"

    override fun connect() = Unit

    override fun disconnect() = Unit

    override fun emit(
        event: String,
        data: String,
    ) {
        emitted += event to data
    }

    override fun on(
        event: String,
        listener: (String) -> Unit,
    ) = SignalingConnection.Subscription { }

    override fun onConnected(listener: () -> Unit) = Unit
}
