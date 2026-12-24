package cat.xlagunas.user

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isTrue
import cat.xlagunas.user.social.SocialCredential
import cat.xlagunas.user.social.SocialSignInEffect
import cat.xlagunas.user.social.SocialSignInException
import cat.xlagunas.user.social.SocialSignInFailure
import kotlinx.coroutines.awaitCancellation
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class SocialSignInEffectIosTest {
    private val nonces = mutableListOf<String>()
    private val tokens = mutableListOf<String>()
    private val failures = mutableListOf<SocialSignInFailure>()

    private var recomposition by mutableIntStateOf(0)
    private var shown by mutableStateOf(true)

    private fun ComposeUiTest.show(signIn: suspend (String) -> SocialCredential) {
        setContent {
            // Read here so changing them recomposes the effect's caller with new lambdas.
            val generation = recomposition
            if (shown) {
                SocialSignInEffect(
                    nonce = "nonce-1",
                    signIn = { nonce ->
                        nonces += nonce
                        signIn(nonce)
                    },
                    onCredential = { if (generation >= 0) tokens += it.idToken },
                    onFailure = { if (generation >= 0) failures += it },
                )
            }
        }
    }

    @Test
    fun givenNonce_whenShown_thenSignInRunsOnceAndReturnsCredential() =
        runComposeUiTest {
            show { SocialCredential("id-token") }
            waitForIdle()

            assertThat(nonces).containsExactly("nonce-1")
            assertThat(tokens).containsExactly("id-token")
            assertThat(failures).isEmpty()
        }

    @Test
    fun givenNonce_whenRecomposedWithSameNonce_thenNotAskedAgain() =
        runComposeUiTest {
            show { awaitCancellation() }
            waitForIdle()

            recomposition++
            waitForIdle()

            assertThat(nonces).containsExactly("nonce-1")
        }

    @Test
    fun givenSignInRunning_whenEffectLeaves_thenNoFailureReported() =
        runComposeUiTest {
            var cancelled = false
            show {
                try {
                    awaitCancellation()
                } finally {
                    cancelled = true
                }
            }
            waitForIdle()

            shown = false
            waitForIdle()

            assertThat(cancelled).isTrue()
            assertThat(failures).isEmpty()
            assertThat(tokens).isEmpty()
        }

    @Test
    fun givenSignInFailure_whenSigningIn_thenReported() =
        runComposeUiTest {
            show { throw SocialSignInException(SocialSignInFailure.NoAccount) }
            waitForIdle()

            assertThat(failures).containsExactly(SocialSignInFailure.NoAccount)
        }

    @Test
    fun givenUnexpectedException_whenSigningIn_thenUnavailable() =
        runComposeUiTest {
            show { throw IllegalStateException("boom") }
            waitForIdle()

            assertThat(failures).containsExactly(SocialSignInFailure.Unavailable)
        }

    @Test
    fun givenNoNonce_whenShown_thenNotAsked() =
        runComposeUiTest {
            setContent {
                SocialSignInEffect(
                    nonce = null,
                    signIn = {
                        nonces += it
                        SocialCredential("id-token")
                    },
                    onCredential = {},
                    onFailure = {},
                )
            }
            waitForIdle()

            assertThat(nonces).isEmpty()
        }
}
