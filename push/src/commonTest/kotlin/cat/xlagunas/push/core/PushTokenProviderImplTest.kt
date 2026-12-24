package cat.xlagunas.push.core

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isTrue
import cat.xlagunas.push.PushTokenProviderImpl
import cat.xlagunas.push.PushTokenSource
import cat.xlagunas.test.utils.InMemoryKeyValueStore
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class PushTokenProviderImplTest {
    private class FakePushTokenSource : PushTokenSource {
        var failure: Throwable? = null
        var deletions = 0

        override suspend fun getToken(): String {
            failure?.let { throw it }
            return "token-1"
        }

        override suspend fun deleteToken() {
            failure?.let { throw it }
            deletions++
        }
    }

    private val settings = InMemoryKeyValueStore()
    private val source = FakePushTokenSource()
    private val provider = PushTokenProviderImpl(settings, source)

    @Test
    fun givenToken_whenGetPushToken_thenReturnsTheSourceToken() =
        runTest {
            assertThat(provider.getPushToken()).isEqualTo("token-1")
        }

    @Test
    fun givenSourceUnavailable_whenGetPushToken_thenFails() =
        runTest {
            source.failure = IllegalStateException("Play services unavailable")

            assertFailure { provider.getPushToken() }.isInstanceOf<IllegalStateException>()
        }

    @Test
    fun givenToken_whenInvalidated_thenDeletedFromTheSource() =
        runTest {
            provider.invalidatePushToken()

            assertThat(source.deletions).isEqualTo(1)
        }

    @Test
    fun givenMarkedAsRegistered_whenReadByANewProvider_thenStillRegisteredUntilCleared() {
        provider.markTokenAsRegistered()
        assertThat(PushTokenProviderImpl(settings, source).isTokenRegistered()).isTrue()

        provider.clearTokenRegistration()
        assertThat(PushTokenProviderImpl(settings, source).isTokenRegistered()).isFalse()
    }
}
