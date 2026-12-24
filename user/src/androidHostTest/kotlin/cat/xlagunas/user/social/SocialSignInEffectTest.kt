package cat.xlagunas.user.social

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isTrue
import kotlinx.coroutines.awaitCancellation
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SocialSignInEffectTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val nonces = mutableListOf<String>()
    private val tokens = mutableListOf<String>()
    private val failures = mutableListOf<SocialSignInFailure>()

    private var recomposition by mutableIntStateOf(0)
    private var shown by mutableStateOf(true)

    private fun show(signIn: suspend (String) -> SocialCredential) {
        composeRule.setContent {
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
    fun givenNonce_whenShown_thenSignInRunsOnceAndReturnsCredential() {
        show { SocialCredential("id-token") }
        composeRule.waitForIdle()

        assertThat(nonces).containsExactly("nonce-1")
        assertThat(tokens).containsExactly("id-token")
        assertThat(failures).isEmpty()
    }

    @Test
    fun givenNonce_whenRecomposedWithSameNonce_thenNotAskedAgain() {
        show { awaitCancellation() }
        composeRule.waitForIdle()

        recomposition++
        composeRule.waitForIdle()

        assertThat(nonces).containsExactly("nonce-1")
    }

    @Test
    fun givenSignInRunning_whenEffectLeaves_thenNoFailureReported() {
        var cancelled = false
        show {
            try {
                awaitCancellation()
            } finally {
                cancelled = true
            }
        }
        composeRule.waitForIdle()

        shown = false
        composeRule.waitForIdle()

        assertThat(cancelled).isTrue()
        assertThat(failures).isEmpty()
        assertThat(tokens).isEmpty()
    }

    @Test
    fun givenSignInFailure_whenSigningIn_thenReported() {
        show { throw SocialSignInException(SocialSignInFailure.NoAccount) }
        composeRule.waitForIdle()

        assertThat(failures).containsExactly(SocialSignInFailure.NoAccount)
    }

    @Test
    fun givenUnexpectedException_whenSigningIn_thenUnavailable() {
        show { throw IllegalStateException("boom") }
        composeRule.waitForIdle()

        assertThat(failures).containsExactly(SocialSignInFailure.Unavailable)
    }

    @Test
    fun givenNoNonce_whenShown_thenNotAsked() {
        composeRule.setContent {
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
        composeRule.waitForIdle()

        assertThat(nonces).isEmpty()
    }
}
