package cat.xlagunas.contact.core

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.single
import cat.xlagunas.contact.domain.Friend
import cat.xlagunas.contact.ui.ActionState
import cat.xlagunas.contact.ui.add.AddContactAction
import cat.xlagunas.contact.ui.add.AddContactViewModel
import cat.xlagunas.core.persistence.db.FriendEntity
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.LogRecorder
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.http.FakeResponse
import cat.xlagunas.test.utils.http.ResponseGate
import cat.xlagunas.test.utils.http.disconnect
import cat.xlagunas.test.utils.http.heldBy
import cat.xlagunas.test.utils.http.httpError
import cat.xlagunas.test.utils.http.malformedJson
import cat.xlagunas.test.utils.http.ok
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class AddContactRequestCoreTest {
    private val rule = CoreTestRule()

    private val backend = FakeBackend()

    private val logs = LogRecorder()

    private lateinit var harness: ContactCoreHarness

    // The friend found by the search fixture, not stored yet.
    private val jordina = Friend(12, "jordina", "Jordina", null, "jordina@example.com", "NONE")

    private val requestedJordina = FriendEntity(12, 3, "jordina", "Jordina", "jordina@example.com", "", "REQUESTED")

    private fun coreTest(test: () -> Unit) =
        rule.wrap {
            backend.wrap {
                logs.wrap {
                    harness = ContactCoreHarness(backend, rule)
                    try {
                        test()
                    } finally {
                        harness.close()
                    }
                }
            }
        }

    @Test
    fun givenBackendAccepts_whenAddContact_thenRequestSentAndStoredAsRequested() =
        coreTest {
            val viewModel = requestSeeded(ok())

            requestOutcome()
            assertThat(viewModel.actionState.value).isEqualTo(ActionState.Idle)
        }

    @Test
    fun givenBackendAccepts_whenAddContact_thenNoRequestBody() =
        coreTest {
            requestSeeded(ok())

            assertThat(backend.awaitRequest().body).isEmpty()
        }

    @Test
    fun givenMalformedBody_whenAddContact_thenTreatedAsSuccess() =
        coreTest {
            val viewModel = requestSeeded(malformedJson())

            requestOutcome()
            assertThat(viewModel.actionState.value).isEqualTo(ActionState.Idle)
        }

    @Test
    fun givenUnauthorized_whenAddContact_thenStoredContactsUnchangedAndFailed() =
        coreTest {
            assertAddFails(httpError(401))
        }

    @Test
    fun givenForbidden_whenAddContact_thenStoredContactsUnchangedAndFailed() =
        coreTest {
            assertAddFails(httpError(403))
        }

    @Test
    fun givenNotFound_whenAddContact_thenStoredContactsUnchangedAndFailed() =
        coreTest {
            assertAddFails(httpError(404))
        }

    @Test
    fun givenServerError_whenAddContact_thenStoredContactsUnchangedAndFailed() =
        coreTest {
            assertAddFails(httpError(500))
        }

    @Test
    fun givenDisconnect_whenAddContact_thenStoredContactsUnchangedAndFailed() =
        coreTest {
            assertAddFails(disconnect())
        }

    @Test
    fun givenServerError_whenAddContact_thenErrorLogged() =
        coreTest {
            requestSeeded(httpError(500))

            val entry = logs.awaitError()
            assertThat(entry.message).isEqualTo("FriendshipRequest error")
            assertThat(entry.throwable).isNotNull()
        }

    @Test
    fun givenAddHeld_whenAddContact_thenInProgressThenIdle() =
        coreTest {
            runTest {
                harness.givenLoggedInUser()
                val answer = ResponseGate()
                backend.respondTo("PUT", "/contact/12", ok().heldBy(answer))
                val viewModel = harness.addContactViewModel()

                viewModel.actionState.test {
                    assertThat(awaitItem()).isEqualTo(ActionState.Idle)

                    viewModel.addContact(jordina)

                    assertThat(awaitItem()).isEqualTo(ActionState.InProgress(AddContactAction.Add(jordina)))
                    assertThat(backend.awaitRequest().path).isEqualTo("/contact/12")

                    answer.release()

                    assertThat(awaitItem()).isEqualTo(ActionState.Idle)
                }
            }
        }

    @Test
    fun givenAddInFlight_whenAddAgain_thenOnlyOneRequest() =
        coreTest {
            harness.givenLoggedInUser()
            val answer = ResponseGate()
            backend.respondTo("PUT", "/contact/12", ok().heldBy(answer))
            val viewModel = harness.addContactViewModel()

            viewModel.addContact(jordina)
            assertThat(backend.awaitRequest().path).isEqualTo("/contact/12")
            viewModel.addContact(jordina)
            answer.release()
            harness.awaitCallsFinished()

            assertThat(backend.requests.map { it.method to it.path }).containsExactly("PUT" to "/contact/12")
        }

    @Test
    fun givenAddHeld_whenSheetDismissedAndAddFails_thenActionStateStaysIdle() =
        coreTest {
            harness.givenLoggedInUser()
            val answer = ResponseGate()
            backend.respondTo("PUT", "/contact/12", httpError(500).heldBy(answer))
            val viewModel = harness.addContactViewModel()
            viewModel.addContact(jordina)
            assertThat(backend.awaitRequest().path).isEqualTo("/contact/12")

            viewModel.onSheetDismissed()
            answer.release()
            harness.awaitCallsFinished()

            assertThat(viewModel.actionState.value).isEqualTo(ActionState.Idle)
        }

    @Test
    fun givenAddFailed_whenRetry_thenRequestSentAgainAndStored() =
        coreTest {
            val viewModel = requestSeeded(httpError(500))
            assertThat(viewModel.actionState.value).isFailedWith(AddContactAction.Add(jordina))
            backend.respondTo("PUT", "/contact/12", ok())

            viewModel.onErrorHandled(retry = true)
            harness.awaitCallsFinished(count = 2)

            assertThat(backend.requests.map { it.method to it.path })
                .containsExactly("PUT" to "/contact/12", "PUT" to "/contact/12")
            assertThat(harness.storedFriends(3)).single().isEqualTo(requestedJordina)
            assertThat(viewModel.actionState.value).isEqualTo(ActionState.Idle)
        }

    private fun assertAddFails(response: FakeResponse) {
        harness.assertStoredContactsUnchangedAndFailed(
            seeded = emptyList(),
            failedAction = AddContactAction.Add(jordina),
            actionStateOf = { viewModel: AddContactViewModel -> viewModel.actionState.value },
        ) { requestSeeded(response) }
    }

    private fun requestSeeded(response: FakeResponse): AddContactViewModel {
        harness.givenLoggedInUser()
        backend.respondTo("PUT", "/contact/12", response)
        val viewModel = harness.addContactViewModel()
        viewModel.addContact(jordina)
        harness.awaitCallsFinished()
        return viewModel
    }

    private fun requestOutcome() {
        val request = backend.awaitRequest()
        assertThat(request.method).isEqualTo("PUT")
        assertThat(request.path).isEqualTo("/contact/12")
        assertThat(request.header("Authorization")).isEqualTo("token-123")
        assertThat(harness.storedFriends(3)).single().isEqualTo(requestedJordina)
    }
}
