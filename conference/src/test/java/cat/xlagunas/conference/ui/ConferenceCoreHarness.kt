package cat.xlagunas.conference.ui

import cat.xlagunas.call.CallApi
import cat.xlagunas.call.CallConverter
import cat.xlagunas.call.CallRepositoryImpl
import cat.xlagunas.conference.domain.CallTarget
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.user.auth.AuthHeaderPlugin
import cat.xlagunas.user.auth.AuthPreferenceDataStore
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import org.webrtc.EglBase
import java.util.concurrent.ConcurrentHashMap

/**
 * The conference screen wired by hand with the real call creation core underneath. Only the edges
 * are fakes: HTTP ([FakeBackend]), signaling ([FakeSignaling]), WebRTC ([FakeConferenceRepository])
 * and time ([TestClock]).
 */
class ConferenceCoreHarness(
    backend: FakeBackend,
    private val rule: CoreTestRule,
) {
    val signaling = FakeSignaling()
    val repository = FakeConferenceRepository(signaling.newSession.flow())
    val clock = TestClock(rule.testDispatcher.scheduler)

    private val dataStore: AuthDataStore = AuthPreferenceDataStore(MapSettings(ConcurrentHashMap()))

    private val ktorClient: HttpClient =
        HttpClientFactory.ktorClient(backend.engine, backend.url) { install(AuthHeaderPlugin(dataStore)) }

    private val callRepository = CallRepositoryImpl(CallApi(ktorClient), CallConverter())

    fun givenLoggedInUser(token: String = "token-123") {
        dataStore.insertAuthToken(token)
    }

    fun viewModel(target: CallTarget = CallTarget.Incoming("room")): ConferenceViewModel =
        ConferenceViewModel(
            conferenceRepository = repository,
            renderers = repository,
            eglContext = EglBase.Context { 0L },
            signaling = signaling,
            target = target,
            callRepository = callRepository,
            dispatchers = rule.dispatchers,
            mediaControls = repository,
            clock = clock,
        )

    fun close() {
        ktorClient.close()
    }
}
