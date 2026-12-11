package cat.xlagunas.user.core

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotIn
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
import cat.xlagunas.user.login.InvalidLoginState
import cat.xlagunas.user.login.LoginState
import cat.xlagunas.user.login.SuccessLoginState
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class LoginCoreTest {
    @get:Rule
    val rule = CoreTestRule()

    @get:Rule
    val backend = FakeBackend()

    private lateinit var harness: UserCoreHarness

    @Before
    fun setUp() {
        harness = UserCoreHarness(backend, rule)
    }

    @After
    fun tearDown() {
        harness.close()
    }

    @Test
    fun givenLoginCalledTwiceQuickly_whenLogin_thenOnlyOneAuthRequestIsSent() {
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
    fun givenValidCredentials_whenLogin_thenSuccessAndNavigatesToContacts() {
        givenBackendAcceptsLogin()

        runLogin {
            assertThat(awaitItem()).isEqualTo(LoginState.Loading)
            assertThat(awaitItem()).isEqualTo(SuccessLoginState)
            assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToContacts)
        }
    }

    @Test
    fun givenValidCredentials_whenLogin_thenWelcomeBackPostedAndNavigatesToContacts() {
        givenBackendAcceptsLogin()

        runLogin {
            assertThat(awaitItem()).isEqualTo(LoginState.Loading)
            assertThat(awaitItem()).isEqualTo(SuccessLoginState)
            assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToContacts)
            assertThat(harness.appMessages.pending.value).isEqualTo(AppMessage.WelcomeBack("anna"))
        }
    }

    @Test
    fun givenUnauthorized_whenLogin_thenNoMessagePosted() {
        backend.respondTo("POST", "/auth", httpError(401))

        runLogin {
            assertThat(awaitItem()).isEqualTo(LoginState.Loading)
            assertThat(awaitItem()).isEqualTo(InvalidLoginState("Authentication error"))
            harness.awaitHttpIdle()
            assertThat(harness.appMessages.pending.value).isNull()
        }
    }

    @Test
    fun givenValidCredentials_whenLogin_thenSendsCredentialsAndAuthorizedRequests() {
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
    fun givenValidCredentials_whenLogin_thenSessionPersisted() {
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
    fun givenUnauthorized_whenLogin_thenAuthenticationErrorAndNoSession() {
        backend.respondTo("POST", "/auth", httpError(401))

        runLogin {
            assertThat(awaitItem()).isEqualTo(LoginState.Loading)
            assertThat(awaitItem()).isEqualTo(InvalidLoginState("Authentication error"))
            assertNoNavigation()
            assertThat(harness.dataStore.isAuthTokenAvailable()).isFalse()
            assertThat(backend.requests.map { it.path }).containsExactly("/auth")
        }
    }

    @Test
    fun givenConflict_whenLogin_thenAlreadyRegisteredError() {
        backend.respondTo("POST", "/auth", httpError(409))

        runLogin {
            assertThat(awaitItem()).isEqualTo(LoginState.Loading)
            assertThat(awaitItem()).isEqualTo(InvalidLoginState("User already registered"))
            assertNoNavigation()
        }
    }

    @Test
    fun givenServerError_whenLogin_thenRawErrorMessageAndNoNavigation() {
        backend.respondTo("POST", "/auth", httpError(500))

        runLogin {
            assertThat(awaitItem()).isEqualTo(LoginState.Loading)
            assertRawErrorMessage(awaitItem())
            assertNoNavigation()
        }
    }

    @Test
    fun givenDisconnect_whenLogin_thenRawErrorMessageAndNoNavigation() {
        backend.respondTo("POST", "/auth", disconnect())

        runLogin {
            assertThat(awaitItem()).isEqualTo(LoginState.Loading)
            assertRawErrorMessage(awaitItem())
            assertNoNavigation()
        }
    }

    @Test
    fun givenMalformedAuthResponse_whenLogin_thenErrorAndNoNavigation() {
        backend.respondTo("POST", "/auth", malformedJson())

        runLogin {
            assertThat(awaitItem()).isEqualTo(LoginState.Loading)
            assertThat(awaitItem()).isInstanceOf(InvalidLoginState::class)
            assertNoNavigation()
        }
    }

    @Test
    fun givenUserFetchFails_whenLogin_thenErrorAndNoUserPersisted() {
        backend.respondTo("POST", "/auth", ok("user/auth_token.json"))
        backend.respondTo("GET", "/user/", httpError(500))

        runLogin {
            assertThat(awaitItem()).isEqualTo(LoginState.Loading)
            assertThat(awaitItem()).isInstanceOf(InvalidLoginState::class)
            assertNoNavigation()
            assertThat(harness.dataStore.getCurrentUserId()).isEqualTo(-1L)
            assertThat(harness.userDao.loadAllByUserId(3)).isEmpty()
            assertThat(harness.dataStore.isAuthTokenAvailable()).isFalse()
        }
    }

    @Test
    fun givenForbidden_whenLogin_thenErrorAndNoNavigation() {
        backend.respondTo("POST", "/auth", httpError(403))

        runLogin {
            assertThat(awaitItem()).isEqualTo(LoginState.Loading)
            assertThat(awaitItem()).isInstanceOf(InvalidLoginState::class)
            assertNoNavigation()
            assertThat(harness.dataStore.isAuthTokenAvailable()).isFalse()
        }
    }

    @Test
    fun givenUserFetchUnauthorized_whenLogin_thenAuthenticationErrorAndNoSession() {
        givenUserFetchFailsWith(httpError(401))

        runLogin {
            assertThat(awaitItem()).isEqualTo(LoginState.Loading)
            assertThat(awaitItem()).isEqualTo(InvalidLoginState("Authentication error"))
            assertNoSession()
        }
    }

    @Test
    fun givenUserFetchDisconnects_whenLogin_thenErrorAndNoSession() {
        givenUserFetchFailsWith(disconnect())

        runLogin {
            assertThat(awaitItem()).isEqualTo(LoginState.Loading)
            assertThat(awaitItem()).isInstanceOf(InvalidLoginState::class)
            assertNoSession()
        }
    }

    @Test
    fun givenNotFound_whenLogin_thenRawErrorMessageAndNoSession() {
        backend.respondTo("POST", "/auth", httpError(404))

        runLogin {
            assertThat(awaitItem()).isEqualTo(LoginState.Loading)
            assertRawErrorMessage(awaitItem())
            assertNoSession()
        }
    }

    @Test
    fun givenUserFetchForbidden_whenLogin_thenRawErrorMessageAndNoSession() {
        givenUserFetchFailsWith(httpError(403))

        runLogin {
            assertThat(awaitItem()).isEqualTo(LoginState.Loading)
            assertRawErrorMessage(awaitItem())
            assertNoSession()
        }
    }

    @Test
    fun givenUserFetchNotFound_whenLogin_thenRawErrorMessageAndNoSession() {
        givenUserFetchFailsWith(httpError(404))

        runLogin {
            assertThat(awaitItem()).isEqualTo(LoginState.Loading)
            assertRawErrorMessage(awaitItem())
            assertNoSession()
        }
    }

    @Test
    fun givenUserResponseWithoutEmail_whenLogin_thenErrorAndNoSession() {
        backend.respondTo("POST", "/auth", ok("user/auth_token.json"))
        backend.respondTo("GET", "/user/", ok("user/user_anna_without_email.json"))

        runLogin {
            assertThat(awaitItem()).isEqualTo(LoginState.Loading)
            assertThat(awaitItem()).isInstanceOf(InvalidLoginState::class)
            assertNoSession()
        }
    }

    @Test
    fun givenMalformedUserResponse_whenLogin_thenErrorAndNoSession() {
        givenUserFetchFailsWith(malformedJson())

        runLogin {
            assertThat(awaitItem()).isEqualTo(LoginState.Loading)
            assertThat(awaitItem()).isInstanceOf(InvalidLoginState::class)
            assertNoSession()
        }
    }

    @Test
    fun givenPushRegistrationDisconnects_whenLogin_thenStillLoggedIn() {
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
    fun givenPushRegistrationFails_whenLogin_thenStillLoggedIn() {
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
    fun givenPushTokenUnavailable_whenLogin_thenStillLoggedInWithoutTokenRequest() {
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
    fun givenUserResponseWithoutId_whenLogin_thenGenericErrorAndNoSession() {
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
            assertThat(awaitItem()).isEqualTo(InvalidLoginState("Something went wrong"))
            assertNoNavigation()
            assertThat(harness.dataStore.isAuthTokenAvailable()).isFalse()
            assertThat(harness.dataStore.getCurrentUserId()).isEqualTo(-1L)
            assertThat(harness.userDao.loadAllByUserId(1, 3)).isEmpty()
        }
    }

    @Test
    fun givenInvalidCredentials_whenLoginTwice_thenErrorEmittedTwice() =
        runTest {
            backend.respondTo("POST", "/auth", httpError(401))
            val viewModel = harness.loginViewModel()
            viewModel.loginState.test {
                val error = InvalidLoginState("Authentication error")
                assertThat(awaitItem()).isEqualTo(LoginState.Idle)
                viewModel.login("anna", "secret")
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(error)
                viewModel.login("anna", "secret")
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(error)
            }
        }

    @Test
    fun givenLoginResult_whenResultHandled_thenStateIsIdle() =
        runTest {
            backend.respondTo("POST", "/auth", httpError(401))
            val viewModel = harness.loginViewModel()
            viewModel.loginState.test {
                assertThat(awaitItem()).isEqualTo(LoginState.Idle)
                viewModel.login("anna", "secret")
                assertThat(awaitItem()).isEqualTo(LoginState.Loading)
                assertThat(awaitItem()).isEqualTo(InvalidLoginState("Authentication error"))
                viewModel.onLoginResultHandled()
                assertThat(awaitItem()).isEqualTo(LoginState.Idle)
            }
        }

    @Test
    fun givenLoginScreen_whenNavigateToRegistration_thenRegistrationShown() {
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

    // Pins current behaviour, see #164 (the raw technical text reaches the user)
    private fun assertRawErrorMessage(state: LoginState) {
        val message =
            assertThat(state).isInstanceOf(InvalidLoginState::class)
                .transform { it.errorMessage }
        message.given { assertThat(it.isNotBlank()).isTrue() }
        message.isNotIn("Authentication error", "User already registered", "Something went wrong")
    }

    private fun assertNoNavigation() {
        harness.awaitHttpIdle()
        assertThat(harness.navigator.calls.values).hasSize(0)
    }
}
