package cat.xlagunas.viv.social

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isSameInstanceAs
import assertk.assertions.isTrue
import cat.xlagunas.core.scheduler.CoroutineDispatchers
import cat.xlagunas.user.social.SocialSignInException
import cat.xlagunas.user.social.SocialSignInFailure
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import platform.UIKit.UIViewController
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertFailsWith

class NativeSocialSignInTest {
    private val google = FakeNativeGoogle()
    private val screen = UIViewController()

    @Test
    fun givenToken_whenSignIn_thenCredentialWithIt() =
        runTest {
            val credential = signIn()

            google.onToken("id-token")

            assertThat(credential.await().idToken).isEqualTo("id-token")
            assertThat(google.nonces).containsExactly("nonce-1")
            assertThat(google.presenter).isSameInstanceAs(screen)
        }

    @Test
    fun givenCancelled_whenSignIn_thenCancelledFailure() = failsWith(SocialSignInFailure.Cancelled) { google.onCancelled() }

    @Test
    fun givenFailure_whenSignIn_thenUnavailableFailure() = failsWith(SocialSignInFailure.Unavailable) { google.onFailed() }

    @Test
    fun givenTwoAnswers_whenSignIn_thenTheFirstCounts() =
        runTest {
            val credential = signIn()

            google.onToken("id-token")
            google.onToken("other-token")
            google.onFailed()

            assertThat(credential.await().idToken).isEqualTo("id-token")
        }

    @Test
    fun givenScreenGone_whenGoogleAnswers_thenNothingHappens() =
        runTest {
            val credential = signIn()
            credential.cancel()

            google.onToken("id-token")
            google.onCancelled()

            assertThat(credential.isCancelled).isTrue()
        }

    @Test
    fun givenAnyThread_whenSignOut_thenGoogleIsCalledOnTheMainDispatcher() =
        runTest {
            val main = CountingDispatcher()
            google.onSignOut = { assertThat(main.running).isTrue() }

            NativeSocialSignOut(google, dispatchers(main)).signOut()

            assertThat(google.signOuts).isEqualTo(1)
        }

    @Test
    fun givenNoGoogle_whenSignOut_thenNothingFails() =
        runTest {
            NativeSocialSignOut(null, dispatchers()).signOut()

            assertThat(google.nonces).isEmpty()
        }

    private fun failsWith(
        failure: SocialSignInFailure,
        answer: () -> Unit,
    ) = runTest {
        // Caught inside: a failed child would fail the whole test.
        val result = async(start = CoroutineStart.UNDISPATCHED) { runCatching { signInNow() } }

        answer()

        val error = assertFailsWith<SocialSignInException> { result.await().getOrThrow() }
        assertThat(error.failure).isEqualTo(failure)
    }

    private fun TestScope.signIn() = async(start = CoroutineStart.UNDISPATCHED) { signInNow() }

    private suspend fun signInNow() = NativeSocialSignIn(google, dispatchers()) { screen }.signIn("nonce-1")

    private fun dispatchers(main: CoroutineDispatcher = UnconfinedTestDispatcher()) =
        CoroutineDispatchers(io = UnconfinedTestDispatcher(), main = main, default = UnconfinedTestDispatcher())

    private class CountingDispatcher : CoroutineDispatcher() {
        var running = false
            private set

        override fun dispatch(
            context: CoroutineContext,
            block: Runnable,
        ) {
            running = true
            block.run()
            running = false
        }
    }

    private class FakeNativeGoogle : NativeGoogle {
        val nonces = mutableListOf<String>()
        var presenter: UIViewController? = null
        var signOuts = 0
        var onSignOut: () -> Unit = {}
        lateinit var onToken: (String) -> Unit
        lateinit var onCancelled: () -> Unit
        lateinit var onFailed: () -> Unit

        override fun signIn(
            nonce: String,
            presenter: UIViewController,
            onToken: (String) -> Unit,
            onCancelled: () -> Unit,
            onFailed: () -> Unit,
        ) {
            nonces += nonce
            this.presenter = presenter
            this.onToken = onToken
            this.onCancelled = onCancelled
            this.onFailed = onFailed
        }

        override fun signOut() {
            signOuts++
            onSignOut()
        }
    }
}
