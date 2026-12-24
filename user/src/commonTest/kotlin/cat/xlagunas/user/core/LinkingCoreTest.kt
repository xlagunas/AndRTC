package cat.xlagunas.user.core

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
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
import cat.xlagunas.user.auth.AuthError
import cat.xlagunas.user.login.InvalidLoginState
import cat.xlagunas.user.login.LoginState
import cat.xlagunas.user.login.LoginViewModel
import cat.xlagunas.user.login.SuccessLoginState
import cat.xlagunas.user.social.SocialCredential
import cat.xlagunas.user.social.SocialSignInFailure
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

/** Linking Google to an existing account while logging in to it. */
class LinkingCoreTest {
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
    fun givenLinking_whenLogin_thenLinksWithTheNewSessionAndSaysSo() =
        coreTest {
            givenBackendAcceptsLogin()
            backend.respondTo("POST", "/user/identities", FakeResponse(code = 204))

            logIn {
                assertThat(awaitItem()).isEqualTo(SuccessLoginState)

                assertLoggedIn(AppMessage.GoogleLinked)
                val link = backend.requests.single { it.path == "/user/identities" }
                assertThat(link.header("Authorization")).isEqualTo("token-123")
                assertThat(link.body).isEqualTo("""{"provider":"google","idToken":"id-token"}""")
                assertThat(backend.requests.map { it.path })
                    .containsExactly("/auth", "/user/", "/user/identities", "/user/", "/token/")
            }
        }

    @Test
    fun givenPermissionNeeded_whenLinked_thenNotificationsPageAndContactsStillSaysSo() =
        coreTest {
            givenBackendAcceptsLogin()
            backend.respondTo("POST", "/user/identities", FakeResponse(code = 204))
            harness.notificationAccess.permissionNeeded = true

            logIn {
                assertThat(awaitItem()).isEqualTo(SuccessLoginState)
                assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToNotifications)

                harness.notificationsViewModel().onAnswered()

                assertThat(harness.navigator.calls.awaitCount(2).last()).isEqualTo(NavigationCall.ToContacts)
                assertThat(harness.appMessages.pending.value).isEqualTo(AppMessage.GoogleLinked)
            }
        }

    @Test
    fun givenPermissionNeeded_whenGoogleNotLinked_thenNotificationsPageAndContactsStillSaysSo() =
        coreTest {
            givenBackendAcceptsLogin()
            backend.respondTo("POST", "/user/identities", httpError(500))
            harness.notificationAccess.permissionNeeded = true

            logIn {
                assertThat(awaitItem()).isEqualTo(SuccessLoginState)
                assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToNotifications)

                harness.notificationsViewModel().onAnswered()

                assertThat(harness.navigator.calls.awaitCount(2).last()).isEqualTo(NavigationCall.ToContacts)
                assertThat(harness.appMessages.pending.value).isEqualTo(AppMessage.GoogleNotLinked)
            }
        }

    @Test
    fun givenLinking_whenWrongPassword_thenErrorAndStillLinking() =
        coreTest {
            backend.respondTo("POST", "/auth", httpError(401))

            logIn { viewModel ->
                assertThat(awaitItem()).isEqualTo(InvalidLoginState(AuthError.InvalidCredentials))
                harness.awaitHttpIdle()
                assertThat(viewModel.linking.value).isTrue()
                assertThat(harness.navigator.calls.values).isEmpty()
                assertThat(backend.requests.map { it.path }).containsExactly("/auth")
            }
        }

    @Test
    fun givenLinking_whenLinkFails_thenLoggedInAndGoogleNotLinked() =
        coreTest {
            givenBackendAcceptsLogin()
            backend.respondTo("POST", "/user/identities", json(409, """{"code":"ALREADY_LINKED"}"""))

            logIn { viewModel ->
                assertThat(awaitItem()).isEqualTo(SuccessLoginState)

                assertLoggedIn(AppMessage.GoogleNotLinked)
                assertThat(viewModel.linking.value).isFalse()
            }
        }

    @Test
    fun givenLinking_whenLinkDisconnectsOr500OrMalformed_thenGoogleNotLinked() =
        coreTest {
            givenBackendAcceptsLogin()

            listOf(disconnect(), httpError(500), httpError(401), malformedJson().copy(code = 500)).forEach { response ->
                backend.respondTo("POST", "/user/identities", response)
                harness.userDao.let { kotlinx.coroutines.runBlocking { it.clearAll() } }
                harness.appMessages.pending.value?.let(harness.appMessages::consume)

                logIn {
                    assertThat(awaitItem()).isEqualTo(SuccessLoginState)
                    harness.awaitHttpIdle()
                    assertThat(harness.appMessages.pending.value).isEqualTo(AppMessage.GoogleNotLinked)
                }
            }
        }

    @Test
    fun givenLinking_whenTokenExpired_thenAsksGoogleOnceAndLinks() =
        coreTest {
            givenBackendAcceptsLogin()
            givenExpiredToken()

            logIn { viewModel ->
                assertThat((awaitItem() as LoginState.RequestingCredential).nonce).isEqualTo("nonce-1")
                backend.respondTo("POST", "/user/identities", FakeResponse(code = 204))

                viewModel.onCredential(SocialCredential("new-token"))

                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(SuccessLoginState)
                assertLoggedIn(AppMessage.GoogleLinked)
                assertThat(backend.requests.last { it.path == "/user/identities" }.body)
                    .isEqualTo("""{"provider":"google","idToken":"new-token"}""")
                assertThat(backend.requests.count { it.path == "/auth/social/nonce" }).isEqualTo(1)
            }
        }

    @Test
    fun givenLinking_whenTokenExpiredAndCancelled_thenLoggedInAndGoogleNotLinked() =
        coreTest {
            givenBackendAcceptsLogin()
            givenExpiredToken()

            logIn { viewModel ->
                assertThat(awaitItem()).isRequestingCredential()

                viewModel.onSignInFailure(SocialSignInFailure.Cancelled)

                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(SuccessLoginState)
                assertLoggedIn(AppMessage.GoogleNotLinked)
                assertThat(viewModel.linking.value).isFalse()
            }
        }

    @Test
    fun givenLinking_whenSecondTokenAlsoRefused_thenLoggedInAndGoogleNotLinked() =
        coreTest {
            givenBackendAcceptsLogin()
            givenExpiredToken()

            logIn { viewModel ->
                assertThat(awaitItem()).isRequestingCredential()

                viewModel.onCredential(SocialCredential("new-token"))

                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(SuccessLoginState)
                assertLoggedIn(AppMessage.GoogleNotLinked)
                assertThat(backend.requests.count { it.path == "/auth/social/nonce" }).isEqualTo(1)
                assertThat(backend.requests.count { it.path == "/user/identities" }).isEqualTo(2)
            }
        }

    @Test
    fun givenLinking_whenTokenExpiredAndNonceFails_thenLoggedInAndGoogleNotLinked() =
        coreTest {
            givenBackendAcceptsLogin()
            givenExpiredToken()
            backend.respondTo("POST", "/auth/social/nonce", httpError(500))

            logIn {
                assertThat(awaitItem()).isEqualTo(SuccessLoginState)
                assertLoggedIn(AppMessage.GoogleNotLinked)
            }
        }

    @Test
    fun givenLinkingCancelled_whenLogin_thenNoLinkRequest() =
        coreTest {
            givenBackendAcceptsLogin()

            logIn(beforeLogin = { it.cancelLinking() }) { viewModel ->
                assertThat(awaitItem()).isEqualTo(SuccessLoginState)

                assertNotLinked()
                assertThat(viewModel.linking.value).isFalse()
            }
        }

    @Test
    fun givenLinking_whenGoingToCreateAccount_thenLinkingCancelled() =
        coreTest {
            harness.pendingSocialLogin.startLinking("id-token")
            val viewModel = harness.loginViewModel()

            viewModel.navigateToRegistration()

            assertThat(harness.pendingSocialLogin.value.value).isNull()
            assertThat(viewModel.linking.value).isFalse()
            assertThat(harness.navigator.calls.values).containsExactly(NavigationCall.ToRegistration)
        }

    @Test
    fun givenNotLinking_whenLogin_thenNoLinkRequest() =
        coreTest {
            givenBackendAcceptsLogin()

            runTest {
                val viewModel = harness.loginViewModel()
                assertThat(viewModel.linking.value).isFalse()
                viewModel.loginState.test {
                    assertThat(awaitItem()).isEqualTo(LoginState.Idle)
                    viewModel.login("anna", "secret")
                    assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                    assertThat(awaitItem()).isEqualTo(SuccessLoginState)
                    assertNotLinked()
                }
            }
        }

    @Test
    fun givenAskingGoogle_whenLoginAgain_thenIgnored() =
        coreTest {
            givenBackendAcceptsLogin()
            givenExpiredToken()

            logIn { viewModel ->
                assertThat(awaitItem()).isRequestingCredential()

                viewModel.login("anna", "secret")

                harness.awaitHttpIdle()
                assertThat(backend.requests.count { it.path == "/auth" }).isEqualTo(1)
                expectNoEvents()
            }
        }

    @Test
    fun givenAskingGoogle_whenScreenLeft_thenTokenDropped() =
        coreTest {
            givenBackendAcceptsLogin()
            givenExpiredToken()

            logIn {
                assertThat(awaitItem()).isRequestingCredential()

                harness.leaveScreens()

                assertThat(harness.pendingSocialLogin.value.value).isNull()
            }
        }

    @Test
    fun givenLinkInFlight_whenScreenLeft_thenTokenDropped() =
        coreTest {
            givenBackendAcceptsLogin()
            val gate = ResponseGate()
            backend.respondTo("POST", "/user/identities", FakeResponse(code = 204).heldBy(gate))
            harness.pendingSocialLogin.startLinking("id-token")
            val viewModel = harness.loginViewModel()
            viewModel.login("anna", "secret")
            repeat(3) { backend.awaitRequest() }

            harness.leaveScreens()
            gate.release()

            harness.awaitHttpIdle()
            assertThat(harness.pendingSocialLogin.value.value).isNull()
        }

    @Test
    fun givenLinkingOnly_whenScreenLeft_thenKept() =
        coreTest {
            harness.pendingSocialLogin.startLinking("id-token")
            harness.loginViewModel()

            // Navigating to Log in replaces the screen, which must not drop what it was opened for.
            harness.leaveScreens()

            assertThat(harness.pendingSocialLogin.value.value!!.idToken).isEqualTo("id-token")
        }

    private fun givenBackendAcceptsLogin() {
        backend.respondTo("POST", "/auth", ok("user/auth_token.json"))
        backend.respondTo("GET", "/user/", ok("user/user_anna.json"))
        backend.respondTo("PUT", "/token/", ok())
    }

    private fun givenExpiredToken() {
        backend.respondTo("POST", "/user/identities", json(401, """{"code":"INVALID_TOKEN"}"""))
        backend.respondTo("POST", "/auth/social/nonce", ok("user/social_nonce.json"))
    }

    /** Logs in in linking mode; [block] starts after the Loading state. */
    private fun logIn(
        beforeLogin: (LoginViewModel) -> Unit = {},
        block: suspend ReceiveTurbine<LoginState>.(LoginViewModel) -> Unit,
    ) = runTest {
        harness.pendingSocialLogin.startLinking("id-token")
        val viewModel = harness.loginViewModel()
        viewModel.loginState.test {
            assertThat(awaitItem()).isEqualTo(LoginState.Idle)
            beforeLogin(viewModel)
            viewModel.login("anna", "secret")
            assertThat(awaitItem()).isEqualTo(LoginState.Loading)
            block(viewModel)
        }
    }

    private fun assertLoggedIn(message: AppMessage) {
        assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToContacts)
        harness.awaitHttpIdle()
        assertThat(harness.appMessages.pending.value).isEqualTo(message)
        assertThat(harness.dataStore.authToken()).isEqualTo("token-123")
        assertThat(harness.pendingSocialLogin.value.value).isNull()
    }

    private fun assertNotLinked() {
        harness.awaitHttpIdle()
        assertThat(backend.requests.map { it.path }).containsExactly("/auth", "/user/", "/token/")
        assertThat(harness.appMessages.pending.value).isEqualTo(AppMessage.WelcomeBack("anna"))
    }

    private fun assertk.Assert<LoginState>.isRequestingCredential() = given { assertThat(it is LoginState.RequestingCredential).isTrue() }

    private fun json(
        code: Int,
        body: String,
    ) = FakeResponse(code = code, body = body, json = true)
}
