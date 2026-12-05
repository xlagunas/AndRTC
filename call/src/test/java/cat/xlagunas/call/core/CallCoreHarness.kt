package cat.xlagunas.call.core

import cat.xlagunas.call.CallApi
import cat.xlagunas.call.CallConverter
import cat.xlagunas.call.CallRepositoryImpl
import cat.xlagunas.call.CallViewModel
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.RecordingNavigator
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.user.auth.AuthHeaderPlugin
import cat.xlagunas.user.auth.AuthPreferenceDataStore
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp

/**
 * The call feature wired by hand with its production classes. Only HTTP ([FakeBackend])
 * and navigation are fakes.
 */
class CallCoreHarness(
    backend: FakeBackend,
    private val rule: CoreTestRule,
) {
    val navigator = RecordingNavigator()

    val dataStore: AuthDataStore = AuthPreferenceDataStore(MapSettings(java.util.concurrent.ConcurrentHashMap()))

    private val ktorClient: HttpClient =
        HttpClientFactory.ktorClient(OkHttp.create(), backend.url) { install(AuthHeaderPlugin(dataStore)) }

    private val callRepository = CallRepositoryImpl(CallApi(ktorClient), CallConverter())

    fun givenLoggedInUser(token: String = "token-123") {
        dataStore.insertAuthToken(token)
    }

    fun close() {
        ktorClient.close()
    }

    fun callViewModel() = CallViewModel(callRepository, navigator, rule.testDispatcher)
}
