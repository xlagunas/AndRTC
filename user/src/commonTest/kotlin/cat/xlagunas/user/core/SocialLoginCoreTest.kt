package cat.xlagunas.user.core

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import cat.xlagunas.core.message.AppMessage
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.NavigationCall
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.http.FakeResponse
import cat.xlagunas.test.utils.http.ResponseGate
import cat.xlagunas.test.utils.http.disconnect
import cat.xlagunas.test.utils.http.heldBy
import cat.xlagunas.test.utils.http.httpError
import cat.xlagunas.test.utils.http.ok
import cat.xlagunas.user.social.PendingSocialLogin
import cat.xlagunas.user.social.SocialCredential
import cat.xlagunas.user.social.SocialError
import cat.xlagunas.user.social.SocialLoginFailure
import cat.xlagunas.user.social.SocialLoginState
import cat.xlagunas.user.social.SocialLoginViewModel
import cat.xlagunas.user.social.SocialSignInFailure
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class SocialLoginCoreTest {
    private val rule = CoreTestRule()
    private val backend = FakeBackend()

    private lateinit var harness: UserCoreHarness

    private fun coreTest(test: () -> Unit) =
        rule.wrap {
            backend.wrap {
                harness = UserCoreHarness(backend, rule)
                try {
                    test()
                } finally {
                    harness.close()
                }
            }
        }

    @Test
    fun givenKnownUser_whenCredentialArrives_thenPushTokenSentAndNavigatesToContacts() =
        coreTest {
            givenNonce()
            backend.respondTo("POST", "/auth/social", ok("user/social_authenticated.json"))
            backend.respondTo("GET", "/user/", ok("user/user_anna.json"))
            backend.respondTo("PUT", "/token/", ok())

            signingIn { viewModel ->
                viewModel.onCredential(SocialCredential("id-token"))
                assertThat(awaitItem()).isEqualTo(SocialLoginState.Working)
                assertThat(awaitItem()).isEqualTo(SocialLoginState.Idle)

                assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToContacts)
                assertThat(harness.appMessages.pending.value).isEqualTo(AppMessage.WelcomeBack("anna"))
                assertThat(backend.requests.map { it.path })
                    .containsExactly("/auth/social/nonce", "/auth/social", "/user/", "/token/")
                assertThat(harness.pendingSocialLogin.value.value).isNull()
            }
        }

    @Test
    fun givenPermissionNeeded_whenGoogleLoginSucceeds_thenNotificationsPage() =
        coreTest {
            givenNonce()
            backend.respondTo("POST", "/auth/social", ok("user/social_authenticated.json"))
            backend.respondTo("GET", "/user/", ok("user/user_anna.json"))
            backend.respondTo("PUT", "/token/", ok())
            harness.notificationAccess.permissionNeeded = true

            signingIn { viewModel ->
                viewModel.onCredential(SocialCredential("id-token"))
                assertThat(awaitItem()).isEqualTo(SocialLoginState.Working)
                assertThat(awaitItem()).isEqualTo(SocialLoginState.Idle)

                assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToNotifications)
                // Contacts shows it once the page is answered.
                assertThat(harness.appMessages.pending.value).isEqualTo(AppMessage.WelcomeBack("anna"))
            }
        }

    @Test
    fun givenNewUser_whenCredentialArrives_thenPendingRegistrationAndNavigatesToSocialRegistration() =
        coreTest {
            givenNonce()
            backend.respondTo("POST", "/auth/social", ok("user/social_registration_required.json"))

            signingIn { viewModel ->
                viewModel.onCredential(SocialCredential("id-token"))
                assertThat(awaitItem()).isEqualTo(SocialLoginState.Working)
                assertThat(awaitItem()).isEqualTo(SocialLoginState.Idle)

                assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToSocialRegistration)
                val pending = harness.pendingSocialLogin.value.value as PendingSocialLogin.Pending.Registration
                assertThat(pending.idToken).isEqualTo("id-token")
                assertThat(pending.suggestion.username).isEqualTo("anna")
            }
        }

    @Test
    fun givenEmailInUse_whenCredentialArrives_thenPendingLinkingAndNavigatesToLogin() =
        coreTest {
            givenNonce()
            backend.respondTo("POST", "/auth/social", json(409, """{"code":"EMAIL_IN_USE"}"""))

            signingIn { viewModel ->
                viewModel.onCredential(SocialCredential("id-token"))
                assertThat(awaitItem()).isEqualTo(SocialLoginState.Working)
                assertThat(awaitItem()).isEqualTo(SocialLoginState.Idle)

                assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToLogin)
                val pending = harness.pendingSocialLogin.value.value as PendingSocialLogin.Pending.Linking
                assertThat(pending.idToken).isEqualTo("id-token")
            }
        }

    @Test
    fun givenCancelled_whenSigningIn_thenIdleWithoutError() =
        coreTest {
            givenNonce()

            signingIn { viewModel ->
                viewModel.onSignInFailure(SocialSignInFailure.Cancelled)
                assertThat(awaitItem()).isEqualTo(SocialLoginState.Idle)
            }
        }

    @Test
    fun givenNoAccount_whenSigningIn_thenFailedWithNoAccount() =
        coreTest {
            givenNonce()

            signingIn { viewModel ->
                viewModel.onSignInFailure(SocialSignInFailure.NoAccount)
                assertThat(awaitItem())
                    .isEqualTo(SocialLoginState.Failed(SocialLoginFailure.SignIn(SocialSignInFailure.NoAccount)))
                viewModel.onFailureShown()
                assertThat(awaitItem()).isEqualTo(SocialLoginState.Idle)
            }
        }

    @Test
    fun givenServerError_whenCredentialArrives_thenFailedAndNothingPending() =
        coreTest {
            givenNonce()
            backend.respondTo("POST", "/auth/social", httpError(500))

            signingIn { viewModel ->
                viewModel.onCredential(SocialCredential("id-token"))
                assertThat(awaitItem()).isEqualTo(SocialLoginState.Working)
                assertThat(awaitItem()).isEqualTo(failed(SocialError.Unknown))

                harness.awaitHttpIdle()
                assertThat(harness.navigator.calls.values).isEmpty()
                assertThat(harness.pendingSocialLogin.value.value).isNull()
            }
        }

    @Test
    fun givenNonceRequestFails_whenStart_thenFailed() =
        coreTest {
            backend.respondTo("POST", "/auth/social/nonce", disconnect())

            runTest {
                val viewModel = harness.socialLoginViewModel()
                viewModel.state.test {
                    assertThat(awaitItem()).isEqualTo(SocialLoginState.Idle)
                    viewModel.start()
                    assertThat(awaitItem()).isEqualTo(SocialLoginState.Working)
                    assertThat(awaitItem()).isEqualTo(failed(SocialError.Unknown))
                }
            }
        }

    @Test
    fun givenStartCalledTwice_whenWorking_thenOneNonceRequest() =
        coreTest {
            val gate = ResponseGate()
            backend.respondTo("POST", "/auth/social/nonce", ok("user/social_nonce.json").heldBy(gate))

            runTest {
                val viewModel = harness.socialLoginViewModel()
                viewModel.state.test {
                    assertThat(awaitItem()).isEqualTo(SocialLoginState.Idle)
                    viewModel.start()
                    assertThat(awaitItem()).isEqualTo(SocialLoginState.Working)
                    viewModel.start()
                    gate.release()
                    assertThat(awaitItem()).isInstanceOf<SocialLoginState.RequestingCredential>()
                    // Also while the account picker is open.
                    viewModel.start()
                    harness.awaitHttpIdle()
                    assertThat(backend.requests.map { it.path }).containsExactly("/auth/social/nonce")
                    expectNoEvents()
                }
            }
        }

    @Test
    fun givenCredentialOutsideRequestingState_whenItArrives_thenIgnored() =
        coreTest {
            val viewModel = harness.socialLoginViewModel()

            viewModel.onCredential(SocialCredential("id-token"))
            viewModel.onSignInFailure(SocialSignInFailure.Unavailable)

            harness.awaitHttpIdle()
            assertThat(backend.requests).isEmpty()
            assertThat(viewModel.state.value).isEqualTo(SocialLoginState.Idle)
        }

    @Test
    fun givenPendingLinking_whenStart_thenPendingCleared() =
        coreTest {
            givenNonce()
            harness.pendingSocialLogin.startLinking("old-token")

            signingIn { assertThat(harness.pendingSocialLogin.value.value).isNull() }
        }

    private fun givenNonce() = backend.respondTo("POST", "/auth/social/nonce", ok("user/social_nonce.json"))

    /** Starts the flow and runs [block] once the ViewModel is asking for the Google account. */
    private fun signingIn(block: suspend ReceiveTurbine<SocialLoginState>.(SocialLoginViewModel) -> Unit) =
        runTest {
            val viewModel = harness.socialLoginViewModel()
            viewModel.state.test {
                assertThat(awaitItem()).isEqualTo(SocialLoginState.Idle)
                viewModel.start()
                assertThat(awaitItem()).isEqualTo(SocialLoginState.Working)
                assertThat((awaitItem() as SocialLoginState.RequestingCredential).nonce).isEqualTo("nonce-1")
                block(viewModel)
            }
        }

    private fun failed(error: SocialError) = SocialLoginState.Failed(SocialLoginFailure.Server(error))

    private fun json(
        code: Int,
        body: String,
    ) = FakeResponse(code = code, body = body, json = true)
}
