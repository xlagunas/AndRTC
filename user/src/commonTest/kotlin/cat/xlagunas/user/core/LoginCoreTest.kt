package cat.xlagunas.user.core

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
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
import cat.xlagunas.user.login.SuccessLoginState
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test

class LoginCoreTest {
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
    fun givenLoginCalledTwiceQuickly_whenLogin_thenOnlyOneAuthRequestIsSent() =
        coreTest {
            // The first request is held so that the second login() call always finds the first one in flight.
            val gate = ResponseGate()
            givenBackendAcceptsLogin(authGate = gate)

            runTest {
                val viewModel = harness.loginViewModel()
                viewModel.loginState.test {
                    assertThat(awaitItem()).isEqualTo(LoginState.Idle)
                    viewModel.login("anna", "secret")
                    assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                    viewModel.login("anna", "secret")
                    gate.release()
                    assertThat(awaitItem()).isEqualTo(SuccessLoginState)
                    harness.awaitHttpIdle()
                    assertThat(backend.requests.filter { it.method == "POST" && it.path == "/auth" }.size).isEqualTo(1)
                }
            }
        }

    @Test
    fun givenValidCredentials_whenLogin_thenSuccessAndNavigatesToContacts() =
        coreTest {
            givenBackendAcceptsLogin()

            runLogin {
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(SuccessLoginState)
                assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToContacts)
            }
        }

    @Test
    fun givenValidCredentials_whenLogin_thenWelcomeBackPostedAndNavigatesToContacts() =
        coreTest {
            givenBackendAcceptsLogin()

            runLogin {
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(SuccessLoginState)
                assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToContacts)
                assertThat(harness.appMessages.pending.value).isEqualTo(AppMessage.WelcomeBack("anna"))
            }
        }

    @Test
    fun givenPermissionNeeded_whenLoginSucceeds_thenNotificationsPage() =
        coreTest {
            givenBackendAcceptsLogin()
            harness.notificationAccess.permissionNeeded = true

            runLogin {
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(SuccessLoginState)
                assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToNotifications)
                // Contacts shows it once the page is answered.
                assertThat(harness.appMessages.pending.value).isEqualTo(AppMessage.WelcomeBack("anna"))
            }
        }

    @Test
    fun givenPageAnsweredAndLoggedOut_whenLoginSucceeds_thenNotificationsPageAgain() =
        coreTest {
            givenBackendAcceptsLogin()
            harness.notificationAccess.permissionNeeded = true
            harness.givenLoggedInUser()
            harness.notificationsViewModel().onAnswered()
            harness.profileViewModel().logout()
            assertThat(harness.navigator.calls.awaitCount(2)).containsExactly(NavigationCall.ToContacts, NavigationCall.ToLogin)

            runLogin {
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(SuccessLoginState)
                assertThat(harness.navigator.calls.awaitCount(3).last()).isEqualTo(NavigationCall.ToNotifications)
            }
        }

    @Test
    fun givenUnauthorized_whenLogin_thenNoMessagePosted() =
        coreTest {
            backend.respondTo("POST", "/auth", httpError(401))

            runLogin {
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(InvalidLoginState(AuthError.InvalidCredentials))
                harness.awaitHttpIdle()
                assertThat(harness.appMessages.pending.value).isNull()
            }
        }

    @Test
    fun givenValidCredentials_whenLogin_thenSendsCredentialsAndAuthorizedRequests() =
        coreTest {
            givenBackendAcceptsLogin()

            runLogin {
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(SuccessLoginState)

                val auth = backend.awaitRequest()
                assertThat(auth.method).isEqualTo("POST")
                assertThat(auth.path).isEqualTo("/auth")
                assertThat(auth.body).isEqualTo("""{"username":"anna","password":"secret"}""")
                val user = backend.awaitRequest()
                assertThat(user.method).isEqualTo("GET")
                assertThat(user.path).isEqualTo("/user/")
                assertThat(user.header("Authorization")).isEqualTo("token-123")
                val token = backend.awaitRequest()
                assertThat(token.method).isEqualTo("PUT")
                assertThat(token.path).isEqualTo("/token/")
                assertThat(token.body).isEqualTo("""{"value":"push-token-1","platform":"ANDROID"}""")
                assertThat(token.header("Authorization")).isEqualTo("token-123")
            }
        }

    @Test
    fun givenValidCredentials_whenLogin_thenSessionPersisted() =
        coreTest {
            givenBackendAcceptsLogin()

            runLogin {
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(SuccessLoginState)

                assertThat(harness.dataStore.authToken()).isEqualTo("token-123")
                assertThat(harness.dataStore.getCurrentUserId()).isEqualTo(3L)
                assertThat(harness.userDao.loadAllByUserId(3).map { it.username }).containsExactly("anna")
                assertThat(harness.pushTokenProvider.isTokenRegistered()).isTrue()
            }
        }

    @Test
    fun givenUnauthorized_whenLogin_thenAuthenticationErrorAndNoSession() =
        coreTest {
            backend.respondTo("POST", "/auth", httpError(401))

            runLogin {
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(InvalidLoginState(AuthError.InvalidCredentials))
                assertNoNavigation()
                assertThat(harness.dataStore.isAuthTokenAvailable()).isFalse()
                assertThat(backend.requests.map { it.path }).containsExactly("/auth")
            }
        }

    @Test
    fun givenConflict_whenLogin_thenAlreadyRegisteredError() =
        coreTest {
            backend.respondTo("POST", "/auth", httpError(409))

            runLogin {
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(InvalidLoginState(AuthError.AlreadyRegistered))
                assertNoNavigation()
            }
        }

    @Test
    fun givenServerError_whenLogin_thenGenericErrorAndNoNavigation() =
        coreTest {
            backend.respondTo("POST", "/auth", httpError(500))

            runLogin {
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(InvalidLoginState(AuthError.Unknown))
                assertNoNavigation()
            }
        }

    @Test
    fun givenDisconnect_whenLogin_thenGenericErrorAndNoNavigation() =
        coreTest {
            backend.respondTo("POST", "/auth", disconnect())

            runLogin {
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(InvalidLoginState(AuthError.Unknown))
                assertNoNavigation()
            }
        }

    @Test
    fun givenMalformedAuthResponse_whenLogin_thenErrorAndNoNavigation() =
        coreTest {
            backend.respondTo("POST", "/auth", malformedJson())

            runLogin {
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(InvalidLoginState(AuthError.Unknown))
                assertNoNavigation()
            }
        }

    @Test
    fun givenUserFetchFails_whenLogin_thenErrorAndNoUserPersisted() =
        coreTest {
            backend.respondTo("POST", "/auth", ok("user/auth_token.json"))
            backend.respondTo("GET", "/user/", httpError(500))

            runLogin {
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(InvalidLoginState(AuthError.Unknown))
                assertNoNavigation()
                assertThat(harness.dataStore.getCurrentUserId()).isEqualTo(-1L)
                assertThat(harness.userDao.loadAllByUserId(3)).isEmpty()
                assertThat(harness.dataStore.isAuthTokenAvailable()).isFalse()
            }
        }

    @Test
    fun givenForbidden_whenLogin_thenErrorAndNoNavigation() =
        coreTest {
            backend.respondTo("POST", "/auth", httpError(403))

            runLogin {
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(InvalidLoginState(AuthError.InvalidCredentials))
                assertNoNavigation()
                assertThat(harness.dataStore.isAuthTokenAvailable()).isFalse()
            }
        }

    @Test
    fun givenUserFetchUnauthorized_whenLogin_thenAuthenticationErrorAndNoSession() =
        coreTest {
            givenUserFetchFailsWith(httpError(401))

            runLogin {
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(InvalidLoginState(AuthError.InvalidCredentials))
                assertNoSession()
            }
        }

    @Test
    fun givenUserFetchDisconnects_whenLogin_thenErrorAndNoSession() =
        coreTest {
            givenUserFetchFailsWith(disconnect())

            runLogin {
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(InvalidLoginState(AuthError.Unknown))
                assertNoSession()
            }
        }

    @Test
    fun givenNotFound_whenLogin_thenGenericErrorAndNoSession() =
        coreTest {
            backend.respondTo("POST", "/auth", httpError(404))

            runLogin {
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(InvalidLoginState(AuthError.Unknown))
                assertNoSession()
            }
        }

    @Test
    fun givenUserFetchForbidden_whenLogin_thenAuthenticationErrorAndNoSession() =
        coreTest {
            givenUserFetchFailsWith(httpError(403))

            runLogin {
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(InvalidLoginState(AuthError.InvalidCredentials))
                assertNoSession()
            }
        }

    @Test
    fun givenUserFetchNotFound_whenLogin_thenGenericErrorAndNoSession() =
        coreTest {
            givenUserFetchFailsWith(httpError(404))

            runLogin {
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(InvalidLoginState(AuthError.Unknown))
                assertNoSession()
            }
        }

    @Test
    fun givenUserResponseWithoutEmail_whenLogin_thenErrorAndNoSession() =
        coreTest {
            backend.respondTo("POST", "/auth", ok("user/auth_token.json"))
            backend.respondTo("GET", "/user/", ok("user/user_anna_without_email.json"))

            runLogin {
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(InvalidLoginState(AuthError.Unknown))
                assertNoSession()
            }
        }

    @Test
    fun givenMalformedUserResponse_whenLogin_thenErrorAndNoSession() =
        coreTest {
            givenUserFetchFailsWith(malformedJson())

            runLogin {
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(InvalidLoginState(AuthError.Unknown))
                assertNoSession()
            }
        }

    @Test
    fun givenPushRegistrationDisconnects_whenLogin_thenStillLoggedIn() =
        coreTest {
            givenBackendAcceptsLogin()
            backend.respondTo("PUT", "/token/", disconnect())

            runLogin {
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(SuccessLoginState)
                assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToContacts)
                assertThat(harness.pushTokenProvider.isTokenRegistered()).isFalse()
            }
        }

    @Test
    fun givenPushRegistrationFails_whenLogin_thenStillLoggedIn() =
        coreTest {
            givenBackendAcceptsLogin()
            backend.respondTo("PUT", "/token/", httpError(500))

            runLogin {
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(SuccessLoginState)
                assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToContacts)
                assertThat(harness.pushTokenProvider.isTokenRegistered()).isFalse()
            }
        }

    @Test
    fun givenPushTokenUnavailable_whenLogin_thenStillLoggedInWithoutTokenRequest() =
        coreTest {
            givenBackendAcceptsLogin()
            harness.pushTokenProvider.failure = IOException("Firebase unavailable")

            runLogin {
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(SuccessLoginState)
                assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToContacts)
                assertThat(backend.requests.map { it.path }).containsExactly("/auth", "/user/")
            }
        }

    @Test
    fun givenUserResponseWithoutId_whenLogin_thenGenericErrorAndNoSession() =
        coreTest {
            backend.respondTo("POST", "/auth", ok("user/auth_token.json"))
            backend.respondTo(
                "GET",
                "/user/",
                FakeResponse(
                    code = 200,
                    body = """{"username":"anna","firstname":"Anna","lastname":"Puig","email":"anna@example.com"}""",
                    json = true,
                ),
            )

            runLogin {
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(InvalidLoginState(AuthError.Unknown))
                assertNoNavigation()
                assertThat(harness.dataStore.isAuthTokenAvailable()).isFalse()
                assertThat(harness.dataStore.getCurrentUserId()).isEqualTo(-1L)
                assertThat(harness.userDao.loadAllByUserId(1, 3)).isEmpty()
            }
        }

    @Test
    fun givenInvalidCredentials_whenLoginTwice_thenErrorEmittedTwice() =
        coreTest {
            runTest {
                backend.respondTo("POST", "/auth", httpError(401))
                val viewModel = harness.loginViewModel()
                viewModel.loginState.test {
                    val error = InvalidLoginState(AuthError.InvalidCredentials)
                    assertThat(awaitItem()).isEqualTo(LoginState.Idle)
                    viewModel.login("anna", "secret")
                    assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                    assertThat(awaitItem()).isEqualTo(error)
                    viewModel.login("anna", "secret")
                    assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                    assertThat(awaitItem()).isEqualTo(error)
                }
            }
        }

    @Test
    fun givenLoginResult_whenResultHandled_thenStateIsIdle() =
        coreTest {
            runTest {
                backend.respondTo("POST", "/auth", httpError(401))
                val viewModel = harness.loginViewModel()
                viewModel.loginState.test {
                    assertThat(awaitItem()).isEqualTo(LoginState.Idle)
                    viewModel.login("anna", "secret")
                    assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                    assertThat(awaitItem()).isEqualTo(InvalidLoginState(AuthError.InvalidCredentials))
                    viewModel.onLoginResultHandled()
                    assertThat(awaitItem()).isEqualTo(LoginState.Idle)
                }
            }
        }

    @Test
    fun givenLoginScreen_whenNavigateToRegistration_thenRegistrationShown() =
        coreTest {
            harness.loginViewModel().navigateToRegistration()

            assertThat(harness.navigator.calls.values).containsExactly(NavigationCall.ToRegistration)
        }

    private fun givenBackendAcceptsLogin(authGate: ResponseGate? = null) {
        val authResponse = ok("user/auth_token.json")
        backend.respondTo("POST", "/auth", authGate?.let { authResponse.heldBy(it) } ?: authResponse)
        backend.respondTo("GET", "/user/", ok("user/user_anna.json"))
        backend.respondTo("PUT", "/token/", ok())
    }

    private fun runLogin(block: suspend ReceiveTurbine<LoginState>.() -> Unit) =
        runTest {
            val viewModel = harness.loginViewModel()
            viewModel.loginState.test {
                assertThat(awaitItem()).isEqualTo(LoginState.Idle)
                viewModel.login("anna", "secret")
                block()
            }
        }

    private fun givenUserFetchFailsWith(response: FakeResponse) {
        backend.respondTo("POST", "/auth", ok("user/auth_token.json"))
        backend.respondTo("GET", "/user/", response)
    }

    private suspend fun assertNoSession() {
        assertNoNavigation()
        assertThat(harness.dataStore.isAuthTokenAvailable()).isFalse()
        assertThat(harness.dataStore.getCurrentUserId()).isEqualTo(-1L)
        assertThat(harness.userDao.loadAllByUserId(3)).isEmpty()
    }

    private fun assertNoNavigation() {
        harness.awaitHttpIdle()
        assertThat(harness.navigator.calls.values).hasSize(0)
    }
}
