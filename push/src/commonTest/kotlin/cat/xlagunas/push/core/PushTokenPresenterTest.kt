package cat.xlagunas.push.core

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.push.PushTokenApi
import cat.xlagunas.push.PushTokenPresenter
import cat.xlagunas.push.PushTokenRepositoryImpl
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.FakePushTokenProvider
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.http.ok
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test

/** iOS hands over its token on every launch, Android only when it changes: both go through onNewToken. */
class PushTokenPresenterTest {
    private class FakeAuthDataStore(private var token: String?) : AuthDataStore {
        private val userId = MutableStateFlow(1L)

        override fun authToken() = token

        override fun isAuthTokenAvailable() = token != null

        override fun insertAuthToken(token: String) {
            this.token = token
        }

        override fun deleteAuthToken() {
            token = null
        }

        override fun getCurrentUserId() = userId.value

        override fun updateCurrentUserId(userId: Long) {
            this.userId.value = userId
        }

        override fun observeCurrentUserId() = userId

        override fun deleteUserPreferences() = deleteAuthToken()
    }

    private val rule = CoreTestRule()
    private val backend = FakeBackend()

    private fun presenter(authToken: String?) =
        PushTokenPresenter(
            PushTokenRepositoryImpl(
                FakePushTokenProvider(),
                PushTokenApi(HttpClientFactory.ktorClient(backend.engine, backend.url)),
                rule.dispatchers,
            ),
            FakeAuthDataStore(authToken),
            rule.testScope,
        )

    private fun coreTest(body: () -> Unit) = rule.wrap { backend.wrap(body) }

    @Test
    fun givenLoggedInUser_whenSameTokenReceivedOnTwoLaunches_thenSentBothTimes() =
        coreTest {
            backend.respondTo("PUT", "/token/", ok())
            val presenter = presenter(authToken = "token-123")

            presenter.onNewToken("push-1")
            backend.awaitIdle()
            presenter.onNewToken("push-1")
            backend.awaitIdle()

            val body = """{"value":"push-1","platform":"ANDROID"}"""
            assertThat(backend.requests.map { it.body }).containsExactly(body, body)
        }

    @Test
    fun givenLoggedOutUser_whenTokenReceived_thenNotSent() =
        coreTest {
            presenter(authToken = null).onNewToken("push-1")
            backend.awaitIdle()

            assertThat(backend.requests).isEmpty()
        }
}
