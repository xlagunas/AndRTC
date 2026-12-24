package cat.xlagunas.push.core

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.push.PushTokenApi
import cat.xlagunas.push.PushTokenRepositoryImpl
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.FakePushTokenProvider
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.http.FakeResponse
import cat.xlagunas.test.utils.http.disconnect
import cat.xlagunas.test.utils.http.httpError
import cat.xlagunas.test.utils.http.malformedJson
import cat.xlagunas.test.utils.http.ok
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test

// The PUT /token/ body is ignored, so a malformed body still succeeds.
class PushTokenRepositoryCoreTest {
    private val rule = CoreTestRule()
    private val backend = FakeBackend()

    private val provider = FakePushTokenProvider()

    private val repository by lazy {
        PushTokenRepositoryImpl(
            provider,
            PushTokenApi(HttpClientFactory.ktorClient(backend.engine, backend.url)),
            rule.dispatchers,
        )
    }

    private fun coreTest(body: suspend TestScope.() -> Unit) = rule.wrap { backend.wrap { runTest(rule.testDispatcher) { body() } } }

    @Test
    fun givenToken_whenRegisterPushToken_thenSendsTokenAndMarksRegistered() =
        coreTest {
            backend.respondTo("PUT", "/token/", ok())

            val result = runCatching { repository.registerPushToken() }

            assertThat(result.isSuccess).isTrue()
            val request = backend.awaitRequest()
            assertThat(request.method).isEqualTo("PUT")
            assertThat(request.path).isEqualTo("/token/")
            assertThat(request.body).isEqualTo("""{"value":"push-token-1","platform":"ANDROID"}""")
            assertThat(provider.isTokenRegistered()).isTrue()
        }

    @Test
    fun givenUnauthorized_whenRegisterPushToken_thenFailsAndNotRegistered() = assertRegistrationFails(httpError(401), expectRequest = true)

    @Test
    fun givenForbidden_whenRegisterPushToken_thenFailsAndNotRegistered() = assertRegistrationFails(httpError(403), expectRequest = true)

    @Test
    fun givenNotFound_whenRegisterPushToken_thenFailsAndNotRegistered() = assertRegistrationFails(httpError(404), expectRequest = true)

    @Test
    fun givenServerError_whenRegisterPushToken_thenFailsAndNotRegistered() = assertRegistrationFails(httpError(500), expectRequest = true)

    @Test
    fun givenDisconnect_whenRegisterPushToken_thenFailsAndNotRegistered() = assertRegistrationFails(disconnect())

    @Test
    fun givenMalformedBody_whenRegisterPushToken_thenSucceedsAndMarksRegistered() =
        coreTest {
            backend.respondTo("PUT", "/token/", malformedJson())

            val result = runCatching { repository.registerPushToken() }

            assertThat(result.isSuccess).isTrue()
            assertThat(backend.awaitRequest().path).isEqualTo("/token/")
            assertThat(provider.isTokenRegistered()).isTrue()
        }

    @Test
    fun givenTokenUnavailable_whenRegisterPushToken_thenFailsWithoutRequest() =
        coreTest {
            provider.failure = IOException("Play services unavailable")

            val result = runCatching { repository.registerPushToken() }

            assertThat(result.isFailure).isTrue()
            assertThat(backend.requests).isEmpty()
            assertThat(provider.isTokenRegistered()).isFalse()
        }

    @Test
    fun givenNewToken_whenRegisterPushTokenWithToken_thenSendsIt() =
        coreTest {
            backend.respondTo("PUT", "/token/", ok())

            val result = runCatching { repository.registerPushToken("push-token-2") }

            assertThat(result.isSuccess).isTrue()
            val request = backend.awaitRequest()
            assertThat(request.method).isEqualTo("PUT")
            assertThat(request.path).isEqualTo("/token/")
            assertThat(request.body).isEqualTo("""{"value":"push-token-2","platform":"ANDROID"}""")
            assertThat(provider.registrationChanges.values).containsExactly(true)
            assertThat(provider.invalidations).isEqualTo(0)
        }

    @Test
    fun givenServerError_whenRegisterPushTokenWithToken_thenRegistrationCleared() =
        coreTest {
            provider.markTokenAsRegistered()
            backend.respondTo("PUT", "/token/", httpError(500))

            val result = runCatching { repository.registerPushToken("push-token-2") }

            assertThat(result.isFailure).isTrue()
            assertThat(provider.registrationChanges.values).containsExactly(true, false)
            assertThat(provider.isTokenRegistered()).isFalse()
            assertThat(provider.invalidations).isEqualTo(0)
        }

    @Test
    fun givenUnauthorized_whenRegisterPushTokenWithToken_thenRegistrationCleared() =
        assertRotatedRegistrationFails(
            httpError(401),
            expectRequest = true,
        )

    @Test
    fun givenForbidden_whenRegisterPushTokenWithToken_thenRegistrationCleared() =
        assertRotatedRegistrationFails(
            httpError(403),
            expectRequest = true,
        )

    @Test
    fun givenNotFound_whenRegisterPushTokenWithToken_thenRegistrationCleared() =
        assertRotatedRegistrationFails(
            httpError(404),
            expectRequest = true,
        )

    @Test
    fun givenDisconnect_whenRegisterPushTokenWithToken_thenRegistrationCleared() = assertRotatedRegistrationFails(disconnect())

    @Test
    fun givenMalformedBody_whenRegisterPushTokenWithToken_thenSucceeds() =
        coreTest {
            backend.respondTo("PUT", "/token/", malformedJson())

            val result = runCatching { repository.registerPushToken("push-token-2") }

            assertThat(result.isSuccess).isTrue()
            assertThat(backend.awaitRequest().path).isEqualTo("/token/")
            assertThat(provider.registrationChanges.values).containsExactly(true)
        }

    @Test
    fun givenProviderFails_whenInvalidatePushToken_thenFails() =
        coreTest {
            provider.failure = IOException("Play services unavailable")

            val result = runCatching { repository.invalidatePushToken() }

            assertThat(result.isFailure).isTrue()
            assertThat(provider.invalidations).isEqualTo(0)
        }

    @Test
    fun givenRegisteredToken_whenInvalidatePushToken_thenProviderInvalidated() =
        coreTest {
            provider.markTokenAsRegistered()

            val result = runCatching { repository.invalidatePushToken() }

            assertThat(result.isSuccess).isTrue()
            assertThat(provider.invalidations).isEqualTo(1)
        }

    private fun assertRegistrationFails(
        response: FakeResponse,
        expectRequest: Boolean = false,
    ) = coreTest {
        backend.respondTo("PUT", "/token/", response)

        val result = runCatching { repository.registerPushToken() }

        assertThat(result.isFailure).isTrue()
        if (expectRequest) assertThat(backend.awaitRequest().path).isEqualTo("/token/")
        assertThat(provider.isTokenRegistered()).isFalse()
    }

    private fun assertRotatedRegistrationFails(
        response: FakeResponse,
        expectRequest: Boolean = false,
    ) = coreTest {
        provider.markTokenAsRegistered()
        backend.respondTo("PUT", "/token/", response)

        val result = runCatching { repository.registerPushToken("push-token-2") }

        assertThat(result.isFailure).isTrue()
        if (expectRequest) assertThat(backend.awaitRequest().path).isEqualTo("/token/")
        assertThat(provider.registrationChanges.values).containsExactly(true, false)
        assertThat(provider.isTokenRegistered()).isFalse()
        assertThat(provider.invalidations).isEqualTo(0)
    }
}
