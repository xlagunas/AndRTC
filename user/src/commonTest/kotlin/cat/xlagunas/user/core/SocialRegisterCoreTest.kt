package cat.xlagunas.user.core

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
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
import cat.xlagunas.test.utils.http.malformedJson
import cat.xlagunas.test.utils.http.ok
import cat.xlagunas.user.social.PendingSocialLogin
import cat.xlagunas.user.social.SocialCredential
import cat.xlagunas.user.social.SocialError
import cat.xlagunas.user.social.SocialLoginFailure
import cat.xlagunas.user.social.SocialLoginState
import cat.xlagunas.user.social.SocialRegisterForm
import cat.xlagunas.user.social.SocialRegisterUiState
import cat.xlagunas.user.social.SocialRegisterViewModel
import cat.xlagunas.user.social.SocialSignInFailure
import cat.xlagunas.user.social.SocialSuggestion
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class SocialRegisterCoreTest {
    private val rule = CoreTestRule()
    private val backend = FakeBackend()

    private lateinit var harness: UserCoreHarness

    private val suggestion = SocialSuggestion("anna", "Anna", "Puig", "anna@example.com", null)

    private val typed = SocialRegisterForm("annap", "Anna Maria", "")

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
    fun givenForm_whenRegister_thenBodySentAndNavigatesToContacts() =
        coreTest {
            givenBackendRegisters()

            onRegisterScreen { viewModel ->
                viewModel.register(SocialRegisterForm("anna", "Anna", "Puig"))
                assertThat(awaitItem().step).isEqualTo(SocialLoginState.Working)
                assertThat(awaitItem().step).isEqualTo(SocialLoginState.Idle)

                assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToContacts)
                assertThat(harness.appMessages.pending.value).isEqualTo(AppMessage.WelcomeBack("anna"))
                assertThat(backend.awaitRequest().body).isEqualTo(
                    """{"provider":"google","idToken":"id-token","username":"anna","firstname":"Anna","lastname":"Puig"}""",
                )
                assertThat(harness.dataStore.authToken()).isEqualTo("token-123")
                assertThat(harness.pendingSocialLogin.value.value).isNull()
            }
        }

    @Test
    fun givenPermissionNeeded_whenGoogleRegistrationSucceeds_thenNotificationsPage() =
        coreTest {
            givenBackendRegisters()
            harness.notificationAccess.permissionNeeded = true

            onRegisterScreen { viewModel ->
                viewModel.register(SocialRegisterForm("anna", "Anna", "Puig"))
                assertThat(awaitItem().step).isEqualTo(SocialLoginState.Working)
                assertThat(awaitItem().step).isEqualTo(SocialLoginState.Idle)

                assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToNotifications)
                assertThat(harness.appMessages.pending.value).isEqualTo(AppMessage.WelcomeBack("anna"))
            }
        }

    @Test
    fun givenPendingRegistration_whenOpened_thenShowsItsSuggestion() =
        coreTest {
            val state = registerViewModel().state.value

            assertThat(state.suggestion).isEqualTo(suggestion)
            assertThat(state.proposedUsername).isNull()
            assertThat(state.step).isEqualTo(SocialLoginState.Idle)
            assertThat(state.accountChanged).isFalse()
        }

    @Test
    fun givenUsernameTaken_whenRegister_thenProposesNewOneAndKeepsPending() =
        coreTest {
            backend.respondTo(
                "POST",
                "/auth/social/register",
                json(409, """{"code":"USERNAME_TAKEN","suggestion":{"username":"anna482","email":"anna@example.com"}}"""),
            )

            onRegisterScreen { viewModel ->
                viewModel.register(typed)
                assertThat(awaitItem().step).isEqualTo(SocialLoginState.Working)
                val state = awaitItem()
                assertThat(state.step).isEqualTo(SocialLoginState.Idle)
                assertThat(state.proposedUsername).isEqualTo("anna482")
                assertThat(state.suggestion).isEqualTo(suggestion)
                assertThat(harness.pendingSocialLogin.value.value!!.idToken).isEqualTo("id-token")
                assertNoNavigation()
            }
        }

    @Test
    fun givenEmailInUse_whenRegister_thenLinkingAndNavigatesToLogin() =
        coreTest {
            backend.respondTo("POST", "/auth/social/register", json(409, """{"code":"EMAIL_IN_USE"}"""))

            onRegisterScreen { viewModel ->
                viewModel.register(typed)
                assertThat(awaitItem().step).isEqualTo(SocialLoginState.Working)
                assertThat(awaitItem().step).isEqualTo(SocialLoginState.Idle)

                assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToLogin)
                assertLinking("id-token")
            }
        }

    @Test
    fun givenServerError_whenRegister_thenFailedAndFormKept() =
        coreTest {
            val responses = listOf(httpError(500), disconnect(), malformedJson(), httpError(401))

            onRegisterScreen { viewModel ->
                responses.forEach { response ->
                    backend.respondTo("POST", "/auth/social/register", response)
                    viewModel.register(typed)
                    assertThat(awaitItem().step).isEqualTo(SocialLoginState.Working)
                    assertThat(awaitItem().step).isEqualTo(failed(SocialError.Unknown))
                    viewModel.onFailureShown()
                    assertThat(awaitItem().step).isEqualTo(SocialLoginState.Idle)
                }
                assertNoNavigation()
                assertThat(harness.pendingSocialLogin.value.value!!.idToken).isEqualTo("id-token")
            }
        }

    @Test
    fun givenExpiredToken_whenSameAccountPicked_thenRegistersWithTypedForm() =
        coreTest {
            givenExpiredToken()

            onRegisterScreen { viewModel ->
                registerUntilAskingGoogle(viewModel)
                givenBackendRegisters()
                backend.respondTo("POST", "/auth/social", registrationRequired("anna@example.com"))

                viewModel.onCredential(SocialCredential("new-token"))
                assertThat(awaitItem().step).isEqualTo(SocialLoginState.Working)
                assertThat(expectMostRecentItemAfterNavigation().accountChanged).isFalse()

                assertThat(backend.requests.last { it.path == "/auth/social/register" }.body).isEqualTo(
                    """{"provider":"google","idToken":"new-token","username":"annap","firstname":"Anna Maria","lastname":""}""",
                )
                assertThat(harness.navigator.calls.values).containsExactly(NavigationCall.ToContacts)
            }
        }

    @Test
    fun givenExpiredToken_whenOtherAccountPicked_thenShowsItsEmailAndDoesNotRegister() =
        coreTest {
            givenExpiredToken()

            onRegisterScreen { viewModel ->
                registerUntilAskingGoogle(viewModel)
                backend.respondTo("POST", "/auth/social", registrationRequired("other@example.com"))

                viewModel.onCredential(SocialCredential("other-token"))
                assertThat(awaitItem().step).isEqualTo(SocialLoginState.Working)
                val state = awaitItem()
                assertThat(state.step).isEqualTo(SocialLoginState.Idle)
                assertThat(state.accountChanged).isEqualTo(true)
                assertThat(state.suggestion!!.email).isEqualTo("other@example.com")

                harness.awaitHttpIdle()
                assertThat(backend.requests.count { it.path == "/auth/social/register" }).isEqualTo(1)
                assertNoNavigation()

                // Only a new tap registers, with the token of the account on screen.
                givenBackendRegisters()
                viewModel.register(typed)
                assertThat(awaitItem().step).isEqualTo(SocialLoginState.Working)
                assertThat(expectMostRecentItemAfterNavigation().step).isEqualTo(SocialLoginState.Idle)
                assertThat(backend.requests.last { it.path == "/auth/social/register" }.body).isEqualTo(
                    """{"provider":"google","idToken":"other-token","username":"annap","firstname":"Anna Maria","lastname":""}""",
                )
            }
        }

    @Test
    fun givenExpiredToken_whenNewTokenBelongsToKnownUser_thenLogsIn() =
        coreTest {
            givenExpiredToken()

            onRegisterScreen { viewModel ->
                registerUntilAskingGoogle(viewModel)
                givenBackendRegisters()
                backend.respondTo("POST", "/auth/social", ok("user/social_authenticated.json"))

                viewModel.onCredential(SocialCredential("new-token"))
                assertThat(awaitItem().step).isEqualTo(SocialLoginState.Working)
                assertThat(expectMostRecentItemAfterNavigation().step).isEqualTo(SocialLoginState.Idle)

                assertThat(backend.requests.count { it.path == "/auth/social/register" }).isEqualTo(1)
                assertThat(harness.navigator.calls.values).containsExactly(NavigationCall.ToContacts)
                assertThat(harness.pendingSocialLogin.value.value).isNull()
            }
        }

    @Test
    fun givenExpiredToken_whenCancelled_thenFormStays() =
        coreTest {
            givenExpiredToken()

            onRegisterScreen { viewModel ->
                registerUntilAskingGoogle(viewModel)

                viewModel.onSignInFailure(SocialSignInFailure.Cancelled)

                val state = awaitItem()
                assertThat(state.step).isEqualTo(SocialLoginState.Idle)
                assertThat(state.suggestion).isEqualTo(suggestion)
                assertNoNavigation()
            }
        }

    @Test
    fun givenExpiredToken_whenNoAccount_thenFailed() =
        coreTest {
            givenExpiredToken()

            onRegisterScreen { viewModel ->
                registerUntilAskingGoogle(viewModel)

                viewModel.onSignInFailure(SocialSignInFailure.NoAccount)

                assertThat(awaitItem().step)
                    .isEqualTo(SocialLoginState.Failed(SocialLoginFailure.SignIn(SocialSignInFailure.NoAccount)))
            }
        }

    @Test
    fun givenExpiredToken_whenNewTokenAlsoRefused_thenFailedWithoutAskingAgain() =
        coreTest {
            givenExpiredToken()

            onRegisterScreen { viewModel ->
                registerUntilAskingGoogle(viewModel)
                backend.respondTo("POST", "/auth/social", registrationRequired("anna@example.com"))

                viewModel.onCredential(SocialCredential("new-token"))

                assertThat(awaitItem().step).isEqualTo(SocialLoginState.Working)
                assertThat(awaitItem().step).isEqualTo(failed(SocialError.InvalidToken))
                harness.awaitHttpIdle()
                assertThat(backend.requests.count { it.path == "/auth/social/nonce" }).isEqualTo(1)
            }
        }

    @Test
    fun givenNothingPending_whenOpened_thenNavigatesToLogin() =
        coreTest {
            val viewModel = harness.socialRegisterViewModel()

            viewModel.onScreenShown()

            assertThat(viewModel.state.value.suggestion).isNull()
            assertThat(harness.navigator.calls.values).containsExactly(NavigationCall.ToLogin)
        }

    @Test
    fun givenPendingRegistration_whenShown_thenStaysOnScreen() =
        coreTest {
            registerViewModel().onScreenShown()

            assertThat(harness.navigator.calls.values).isEmpty()
        }

    @Test
    fun givenHaveAccount_whenTapped_thenLinkingAndNavigatesToLogin() =
        coreTest {
            val viewModel = registerViewModel()

            viewModel.haveAccount()

            assertThat(harness.navigator.calls.values).containsExactly(NavigationCall.ToLogin)
            assertLinking("id-token")
            // The screen that is going away must not send the user to Log in a second time.
            viewModel.onScreenShown()
            assertThat(harness.navigator.calls.values).containsExactly(NavigationCall.ToLogin)
        }

    @Test
    fun givenScreenLeft_whenRegistering_thenPendingCleared() =
        coreTest {
            val gate = ResponseGate()
            backend.respondTo("POST", "/auth/social/register", ok("user/social_authenticated.json").heldBy(gate))
            val viewModel = registerViewModel()
            viewModel.register(typed)
            backend.awaitRequest()

            harness.leaveScreens()
            gate.release()

            harness.awaitHttpIdle()
            assertThat(harness.pendingSocialLogin.value.value).isNull()
            assertThat(harness.dataStore.isAuthTokenAvailable()).isFalse()
            assertThat(harness.navigator.calls.values).isEmpty()
        }

    @Test
    fun givenScreenLeftForLinking_whenCleared_thenPendingKept() =
        coreTest {
            registerViewModel().haveAccount()

            harness.leaveScreens()

            assertLinking("id-token")
        }

    private fun registerViewModel(): SocialRegisterViewModel {
        harness.pendingSocialLogin.startRegistration("id-token", suggestion)
        return harness.socialRegisterViewModel()
    }

    private fun givenBackendRegisters() {
        backend.respondTo("POST", "/auth/social/register", ok("user/social_authenticated.json"))
        backend.respondTo("GET", "/user/", ok("user/user_anna.json"))
        backend.respondTo("PUT", "/token/", ok())
    }

    private fun givenExpiredToken() {
        backend.respondTo("POST", "/auth/social/register", json(401, """{"code":"INVALID_TOKEN"}"""))
        backend.respondTo("POST", "/auth/social/nonce", ok("user/social_nonce.json"))
    }

    private fun registrationRequired(email: String) =
        json(200, """{"status":"REGISTRATION_REQUIRED","suggestion":{"username":"new","email":"$email"}}""")

    private suspend fun ReceiveTurbine<SocialRegisterUiState>.registerUntilAskingGoogle(viewModel: SocialRegisterViewModel) {
        viewModel.register(typed)
        assertThat(awaitItem().step).isEqualTo(SocialLoginState.Working)
        val asking = awaitItem().step
        assertThat(asking).isInstanceOf<SocialLoginState.RequestingCredential>()
        assertThat((asking as SocialLoginState.RequestingCredential).nonce).isEqualTo("nonce-1")
    }

    /** Skips the intermediate states of a flow that ends by leaving the screen. */
    private suspend fun ReceiveTurbine<SocialRegisterUiState>.expectMostRecentItemAfterNavigation(): SocialRegisterUiState {
        var state = awaitItem()
        while (state.step != SocialLoginState.Idle) state = awaitItem()
        return state
    }

    private fun onRegisterScreen(block: suspend ReceiveTurbine<SocialRegisterUiState>.(SocialRegisterViewModel) -> Unit) =
        runTest {
            val viewModel = registerViewModel()
            viewModel.state.test {
                assertThat(awaitItem().step).isEqualTo(SocialLoginState.Idle)
                block(viewModel)
            }
        }

    private fun assertLinking(idToken: String) {
        val pending = harness.pendingSocialLogin.value.value
        assertThat(pending!!).isInstanceOf<PendingSocialLogin.Pending.Linking>()
        assertThat(pending.idToken).isEqualTo(idToken)
    }

    private fun assertNoNavigation() {
        harness.awaitHttpIdle()
        assertThat(harness.navigator.calls.values).isEmpty()
    }

    private fun failed(error: SocialError) = SocialLoginState.Failed(SocialLoginFailure.Server(error))

    private fun json(
        code: Int,
        body: String,
    ) = FakeResponse(code = code, body = body, json = true)
}
