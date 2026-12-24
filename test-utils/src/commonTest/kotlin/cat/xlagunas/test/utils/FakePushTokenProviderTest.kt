package cat.xlagunas.test.utils

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test

class FakePushTokenProviderTest {
    @Test
    fun givenToken_whenGetPushToken_thenReturnsIt() =
        runTest {
            val provider = FakePushTokenProvider(token = "push-1")

            assertThat(provider.getPushToken()).isEqualTo("push-1")
        }

    @Test
    fun givenFailure_whenGetPushToken_thenThrows() =
        runTest {
            val provider = FakePushTokenProvider().apply { failure = IOException("firebase down") }

            assertFailure { provider.getPushToken() }.isInstanceOf(IOException::class)
        }

    @Test
    fun givenRegistered_whenInvalidated_thenNotRegisteredAndCounted() =
        runTest {
            val provider = FakePushTokenProvider()
            provider.markTokenAsRegistered()

            provider.invalidatePushToken()

            assertThat(provider.isTokenRegistered()).isFalse()
            assertThat(provider.invalidations).isEqualTo(1)
        }

    @Test
    fun givenMarkedThenCleared_whenRegistrationChangesRead_thenBothRecordedInOrder() =
        runTest {
            val provider = FakePushTokenProvider()

            provider.markTokenAsRegistered()
            provider.clearTokenRegistration()

            assertThat(provider.isTokenRegistered()).isFalse()
            assertThat(provider.registrationChanges.values).containsExactly(true, false)
            assertThat(provider.invalidations).isEqualTo(0)
        }
}
