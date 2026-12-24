package cat.xlagunas.user.core

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import assertk.assertions.isTrue
import cat.xlagunas.core.persistence.db.FriendEntity
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.http.ResponseGate
import cat.xlagunas.test.utils.http.heldBy
import cat.xlagunas.test.utils.http.httpError
import cat.xlagunas.test.utils.http.ok
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

/** Starting a session while one exists, or while another one is starting. */
@OptIn(ExperimentalCoroutinesApi::class)
class SessionCoreTest {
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
    fun givenStoredSession_whenSecondSessionStarts_thenItReplacesItAndKeepsTheContacts() =
        coreTest {
            backend.respondTo("GET", "/user/", ok("user/user_anna.json"))

            runTest {
                harness.authenticationRepository.startSession("token-1")
                harness.friendDao.insert(FriendEntity(7, 3, "jordi", "Jordi", "jordi@example.com", "", "ACCEPTED"))

                harness.authenticationRepository.startSession("token-2")

                assertThat(harness.dataStore.authToken()).isEqualTo("token-2")
                assertThat(harness.userDao.loadAllByUserId(3).map { it.username }).containsExactly("anna")
                assertThat(harness.friendDao.observeUserFriends(3).first().map { it.username }).containsExactly("jordi")
            }
        }

    @Test
    fun givenStoredSession_whenSecondSessionFails_thenTheFirstOneStays() =
        coreTest {
            backend.respondTo("GET", "/user/", ok("user/user_anna.json"))

            runTest {
                harness.authenticationRepository.startSession("token-1")
                backend.respondTo("GET", "/user/", httpError(500))

                assertFailure { harness.authenticationRepository.startSession("token-2") }

                assertThat(harness.dataStore.authToken()).isEqualTo("token-1")
                assertThat(harness.userDao.loadAllByUserId(3).map { it.username }).containsExactly("anna")
            }
        }

    @Test
    fun givenSessionStarting_whenAnotherOneFails_thenTheStoredUserHasItsToken() =
        coreTest {
            val gate = ResponseGate()
            backend.respondTo("GET", "/user/", ok("user/user_anna.json").heldBy(gate))

            runTest {
                val first = async { harness.authenticationRepository.startSession("token-1") }
                runCurrent()
                assertThat(backend.awaitRequest().header("Authorization")).isEqualTo("token-1")
                backend.respondTo("GET", "/user/", httpError(500))
                val second = async { runCatching { harness.authenticationRepository.startSession("token-2") } }
                runCurrent()

                gate.release()
                first.await()

                assertThat(second.await().isFailure).isTrue()
                assertThat(harness.dataStore.authToken()).isEqualTo("token-1")
                assertThat(harness.userDao.loadAllByUserId(3).map { it.username }).containsExactly("anna")
            }
        }

    @Test
    fun givenNoSession_whenSessionFails_thenNoTokenStays() =
        coreTest {
            backend.respondTo("GET", "/user/", httpError(500))

            runTest {
                assertFailure { harness.authenticationRepository.startSession("token-1") }

                assertThat(harness.dataStore.authToken()).isNull()
            }
        }
}
