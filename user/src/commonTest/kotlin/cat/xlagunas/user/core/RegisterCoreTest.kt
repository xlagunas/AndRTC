package cat.xlagunas.user.core

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.NavigationCall
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.http.ResponseGate
import cat.xlagunas.test.utils.http.disconnect
import cat.xlagunas.test.utils.http.heldBy
import cat.xlagunas.test.utils.http.httpError
import cat.xlagunas.test.utils.http.ok
import cat.xlagunas.user.User
import cat.xlagunas.user.auth.AuthError
import cat.xlagunas.user.register.RegisterForm
import cat.xlagunas.user.register.RegisterUserConverter
import cat.xlagunas.user.register.RegistrationError
import cat.xlagunas.user.register.RegistrationState
import cat.xlagunas.user.register.Success
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class RegisterCoreTest {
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
    fun givenNewUser_whenRegister_thenSuccessAndNavigatesToLogin() =
        coreTest {
            backend.respondTo("PUT", "/user/", ok())

            runRegister {
                assertThat(awaitItem()).isEqualTo(RegistrationState.Loading)
                assertThat(awaitItem()).isEqualTo(Success)
                assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToLogin)
            }
        }

    @Test
    fun givenNewUser_whenRegister_thenSendsUserWithoutAuthorization() =
        coreTest {
            backend.respondTo("PUT", "/user/", ok())

            runRegister {
                assertThat(awaitItem()).isEqualTo(RegistrationState.Loading)
                assertThat(awaitItem()).isEqualTo(Success)

                val request = backend.awaitRequest()
                assertThat(request.body).isEqualTo(
                    """{"username":"anna","firstname":"Anna","lastname":"Puig",""" +
                        """"email":"anna@example.com","profilePic":"https://example.com/anna.png","password":"secret"}""",
                )
                assertThat(request.header("Authorization")).isNull()
            }
        }

    @Test
    fun givenRegisterCalledTwiceQuickly_whenRegister_thenOnlyOneRequestIsSent() =
        coreTest {
            // The first request is held so that the second register() call always finds the first one in flight.
            val gate = ResponseGate()
            backend.respondTo("PUT", "/user/", ok().heldBy(gate))

            runTest {
                val viewModel = harness.registerViewModel()
                viewModel.registrationState.test {
                    assertThat(awaitItem()).isEqualTo(RegistrationState.Idle)
                    viewModel.register(anna())
                    assertThat(awaitItem()).isEqualTo(RegistrationState.Loading)
                    viewModel.register(anna())
                    gate.release()
                    assertThat(awaitItem()).isEqualTo(Success)
                    harness.awaitHttpIdle()
                    assertThat(backend.requests.filter { it.method == "PUT" && it.path == "/user/" }.size).isEqualTo(1)
                }
            }
        }

    @Test
    fun givenFormWithPaddedEmail_whenRegister_thenSendsTrimmedEmail() =
        coreTest {
            backend.respondTo("PUT", "/user/", ok())

            runTest {
                val viewModel = harness.registerViewModel()
                viewModel.registrationState.test {
                    assertThat(awaitItem()).isEqualTo(RegistrationState.Idle)
                    viewModel.register(
                        RegisterUserConverter().toUser(RegisterForm("anna", "Anna", "Puig", "  anna@example.com \n", "secret")),
                    )
                    assertThat(awaitItem()).isEqualTo(RegistrationState.Loading)
                    assertThat(awaitItem()).isEqualTo(Success)
                    assertThat(backend.awaitRequest().body).contains("\"email\":\"anna@example.com\"")
                }
            }
        }

    @Test
    fun givenExistingUsername_whenRegister_thenErrorAndNoNavigation() =
        coreTest {
            backend.respondTo("PUT", "/user/", httpError(409))

            runRegister {
                assertThat(awaitItem()).isEqualTo(RegistrationState.Loading)
                assertThat(awaitItem()).isEqualTo(RegistrationError(AuthError.AlreadyRegistered))
                assertNoNavigation()
            }
        }

    @Test
    fun givenForbidden_whenRegister_thenErrorAndNoNavigation() =
        coreTest {
            backend.respondTo("PUT", "/user/", httpError(403))

            runRegister {
                assertThat(awaitItem()).isEqualTo(RegistrationState.Loading)
                assertThat(awaitItem()).isEqualTo(RegistrationError(AuthError.InvalidCredentials))
                assertNoNavigation()
            }
        }

    @Test
    fun givenUnauthorized_whenRegister_thenErrorAndNoNavigation() =
        coreTest {
            backend.respondTo("PUT", "/user/", httpError(401))

            runRegister {
                assertThat(awaitItem()).isEqualTo(RegistrationState.Loading)
                assertThat(awaitItem()).isEqualTo(RegistrationError(AuthError.InvalidCredentials))
                assertNoNavigation()
            }
        }

    @Test
    fun givenNotFound_whenRegister_thenErrorAndNoNavigation() =
        coreTest {
            backend.respondTo("PUT", "/user/", httpError(404))

            runRegister {
                assertThat(awaitItem()).isEqualTo(RegistrationState.Loading)
                assertThat(awaitItem()).isEqualTo(RegistrationError(AuthError.Unknown))
                assertNoNavigation()
            }
        }

    @Test
    fun givenServerError_whenRegister_thenError() =
        coreTest {
            backend.respondTo("PUT", "/user/", httpError(500))

            runRegister {
                assertThat(awaitItem()).isEqualTo(RegistrationState.Loading)
                assertThat(awaitItem()).isEqualTo(RegistrationError(AuthError.Unknown))
                assertNoNavigation()
            }
        }

    @Test
    fun givenDisconnect_whenRegister_thenError() =
        coreTest {
            backend.respondTo("PUT", "/user/", disconnect())

            runRegister {
                assertThat(awaitItem()).isEqualTo(RegistrationState.Loading)
                assertThat(awaitItem()).isEqualTo(RegistrationError(AuthError.Unknown))
                assertNoNavigation()
            }
        }

    @Test
    fun givenRegistrationResult_whenResultHandled_thenStateIsIdle() =
        coreTest {
            runTest {
                backend.respondTo("PUT", "/user/", httpError(409))
                val viewModel = harness.registerViewModel()
                viewModel.registrationState.test {
                    assertThat(awaitItem()).isEqualTo(RegistrationState.Idle)
                    viewModel.register(anna())
                    assertThat(awaitItem()).isEqualTo(RegistrationState.Loading)
                    assertThat(awaitItem()).isEqualTo(RegistrationError(AuthError.AlreadyRegistered))
                    viewModel.onRegistrationResultHandled()
                    assertThat(awaitItem()).isEqualTo(RegistrationState.Idle)
                }
            }
        }

    private fun anna() = User("anna", "Anna", "Puig", "anna@example.com", "https://example.com/anna.png", "secret")

    private fun runRegister(block: suspend ReceiveTurbine<RegistrationState>.() -> Unit) =
        runTest {
            val viewModel = harness.registerViewModel()
            viewModel.registrationState.test {
                assertThat(awaitItem()).isEqualTo(RegistrationState.Idle)
                viewModel.register(anna())
                block()
            }
        }

    private fun assertNoNavigation() {
        harness.awaitHttpIdle()
        assertThat(harness.navigator.calls.values).isEmpty()
    }
}
