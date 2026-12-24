package cat.xlagunas.conference.ui

import cat.xlagunas.call.CallApi
import cat.xlagunas.call.CallConverter
import cat.xlagunas.call.CallRepositoryImpl
import cat.xlagunas.call.IceServer
import cat.xlagunas.call.IceServerRepository
import cat.xlagunas.call.IceServerRepositoryImpl
import cat.xlagunas.conference.data.ConferenceRepositoryImp
import cat.xlagunas.conference.domain.CallTarget
import cat.xlagunas.conference.domain.ConferenceRepository
import cat.xlagunas.conference.domain.LocalMediaControls
import cat.xlagunas.conference.video.ConferenceRenderers
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.InMemoryKeyValueStore
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.user.auth.AuthHeaderPlugin
import cat.xlagunas.user.auth.AuthPreferenceDataStore
import io.ktor.client.HttpClient

/**
 * The conference screen wired by hand with the real call creation core underneath. Only the edges
 * are fakes: HTTP ([FakeBackend]), signaling ([FakeSignaling]), WebRTC ([FakeConferenceRepository],
 * or only [FakePeerEngine] to run the real negotiation too)
 * and time ([TestClock]). The ICE servers only come from the backend with `loadIceServers`; otherwise
 * there are none, and an incoming call joins its room without waiting for HTTP.
 */
class ConferenceCoreHarness(
    backend: FakeBackend,
    private val rule: CoreTestRule,
    loadIceServers: Boolean = false,
) {
    val signaling = FakeSignaling()
    val repository = FakeConferenceRepository(signaling.newSession.flow())
    val engine = FakePeerEngine()
    val clock = TestClock(rule.testDispatcher.scheduler)

    private val dataStore: AuthDataStore = AuthPreferenceDataStore(InMemoryKeyValueStore())

    private val ktorClient: HttpClient =
        HttpClientFactory.ktorClient(backend.engine, backend.url) { install(AuthHeaderPlugin(dataStore)) }

    private val callRepository = CallRepositoryImpl(CallApi(ktorClient), CallConverter())

    private val iceServerRepository: IceServerRepository =
        if (loadIceServers) IceServerRepositoryImpl(CallApi(ktorClient)) else NoIceServers

    private object NoIceServers : IceServerRepository {
        override suspend fun getIceServers(): List<IceServer> = emptyList()
    }

    fun givenLoggedInUser(token: String = "token-123") {
        dataStore.insertAuthToken(token)
    }

    fun viewModel(target: CallTarget = CallTarget.Incoming("room")): ConferenceViewModel = viewModel(repository, target)

    /** The screen on the real [ConferenceRepositoryImp], with [engine] as the only WebRTC fake. */
    fun negotiatingViewModel(target: CallTarget = CallTarget.Incoming("room")): ConferenceViewModel =
        viewModel(ConferenceRepositoryImp(engine, signaling), target)

    private fun <R> viewModel(
        repository: R,
        target: CallTarget,
    ): ConferenceViewModel where R : ConferenceRepository, R : ConferenceRenderers, R : LocalMediaControls =
        ConferenceViewModel(
            conferenceRepository = repository,
            renderers = repository,
            signaling = signaling,
            target = target,
            callRepository = callRepository,
            iceServerRepository = iceServerRepository,
            dispatchers = rule.dispatchers,
            mediaControls = repository,
            clock = clock,
        )

    fun close() {
        ktorClient.close()
    }
}
