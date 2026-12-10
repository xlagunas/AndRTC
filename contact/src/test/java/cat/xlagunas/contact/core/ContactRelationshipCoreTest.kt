package cat.xlagunas.contact.core

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import cat.xlagunas.contact.domain.Friend
import cat.xlagunas.contact.ui.ActionState
import cat.xlagunas.contact.ui.ContactListState
import cat.xlagunas.contact.ui.ContactViewModel
import cat.xlagunas.contact.ui.home.ContactAction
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
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class ContactRelationshipCoreTest {
    @get:Rule
    val rule = CoreTestRule()

    @get:Rule
    val backend = FakeBackend()

    @get:Rule
    val logs = LogRecorder()

    private lateinit var harness: ContactCoreHarness

    // The friend found by the search fixture, not stored yet.
    private val jordina = Friend(12, "jordina", "Jordina", null, "jordina@example.com", "NONE")

    private val acceptedMarta = marta.toEntity(3).copy(relationShipStatus = "ACCEPTED")

    @Before
    fun setUp() {
        harness = ContactCoreHarness(backend, rule)
    }

    @After
    fun tearDown() {
        harness.close()
    }

    @Test
    fun givenBackendAccepts_whenAcceptContactRequest_thenRequestSentAndStoredAsAccepted() {
        val viewModel = acceptSeeded(ok())

        acceptOutcome()
        assertThat(viewModel.actionState.value).isEqualTo(ActionState.Idle)
    }

    @Test
    fun givenBackendAccepts_whenRejectContactRequest_thenRequestSentAndContactRemoved() {
        val viewModel = rejectSeeded(ok())

        rejectOutcome()
        assertThat(viewModel.actionState.value).isEqualTo(ActionState.Idle)
    }

    @Test
    fun givenBackendAccepts_whenAcceptContactRequest_thenNoRequestBody() {
        acceptSeeded(ok())

        assertThat(backend.awaitRequest().body).isEmpty()
    }

    @Test
    fun givenBackendAccepts_whenRejectContactRequest_thenNoRequestBody() {
        rejectSeeded(ok())

        assertThat(backend.awaitRequest().body).isEmpty()
    }

    @Test
    fun givenUnauthorized_whenAcceptContactRequest_thenStoredContactsUnchangedAndFailed() {
        assertStoredContactsUnchangedAndFailed(::acceptSeeded, httpError(401), ActionState.Failed(ContactAction.Accept(marta)))
    }

    @Test
    fun givenForbidden_whenAcceptContactRequest_thenStoredContactsUnchangedAndFailed() {
        assertStoredContactsUnchangedAndFailed(::acceptSeeded, httpError(403), ActionState.Failed(ContactAction.Accept(marta)))
    }

    @Test
    fun givenNotFound_whenAcceptContactRequest_thenStoredContactsUnchangedAndFailed() {
        assertStoredContactsUnchangedAndFailed(::acceptSeeded, httpError(404), ActionState.Failed(ContactAction.Accept(marta)))
    }

    @Test
    fun givenServerError_whenAcceptContactRequest_thenStoredContactsUnchangedAndFailed() {
        assertStoredContactsUnchangedAndFailed(::acceptSeeded, httpError(500), ActionState.Failed(ContactAction.Accept(marta)))
    }

    @Test
    fun givenDisconnect_whenAcceptContactRequest_thenStoredContactsUnchangedAndFailed() {
        assertStoredContactsUnchangedAndFailed(::acceptSeeded, disconnect(), ActionState.Failed(ContactAction.Accept(marta)))
    }

    @Test
    fun givenMalformedBody_whenAcceptContactRequest_thenTreatedAsSuccess() {
        val viewModel = acceptSeeded(malformedJson())

        acceptOutcome()
        assertThat(viewModel.actionState.value).isEqualTo(ActionState.Idle)
    }

    @Test
    fun givenUnauthorized_whenRejectContactRequest_thenStoredContactsUnchangedAndFailed() {
        assertStoredContactsUnchangedAndFailed(::rejectSeeded, httpError(401), ActionState.Failed(ContactAction.Reject(marta)))
    }

    @Test
    fun givenForbidden_whenRejectContactRequest_thenStoredContactsUnchangedAndFailed() {
        assertStoredContactsUnchangedAndFailed(::rejectSeeded, httpError(403), ActionState.Failed(ContactAction.Reject(marta)))
    }

    @Test
    fun givenNotFound_whenRejectContactRequest_thenStoredContactsUnchangedAndFailed() {
        assertStoredContactsUnchangedAndFailed(::rejectSeeded, httpError(404), ActionState.Failed(ContactAction.Reject(marta)))
    }

    @Test
    fun givenServerError_whenRejectContactRequest_thenStoredContactsUnchangedAndFailed() {
        assertStoredContactsUnchangedAndFailed(::rejectSeeded, httpError(500), ActionState.Failed(ContactAction.Reject(marta)))
    }

    @Test
    fun givenDisconnect_whenRejectContactRequest_thenStoredContactsUnchangedAndFailed() {
        assertStoredContactsUnchangedAndFailed(::rejectSeeded, disconnect(), ActionState.Failed(ContactAction.Reject(marta)))
    }

    @Test
    fun givenMalformedBody_whenRejectContactRequest_thenTreatedAsSuccess() {
        val viewModel = rejectSeeded(malformedJson())

        rejectOutcome()
        assertThat(viewModel.actionState.value).isEqualTo(ActionState.Idle)
    }

    @Test
    fun givenObservingContacts_whenAddContact_thenRequestedFriendEmitted() =
        runTest {
            harness.givenLoggedInUser()
            harness.givenValidCache()
            backend.respondTo("PUT", "/contact/12", ok())
            val contactList = harness.contactViewModel().contactList
            // The DAO emits synchronously under the test dispatchers, so StateFlow conflates the initial Loading.
            assertThat(contactList.value).isEqualTo(ContactListState.Loading)

            contactList.test {
                assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(emptyList<Friend>()))

                harness.addContactViewModel().addContact(jordina)

                assertThat(awaitItem())
                    .isEqualTo(ContactListState.Loaded(listOf(jordina.copy(relationshipStatus = "REQUESTED", image = ""))))
            }
        }

    @Test
    fun givenServerError_whenAcceptContactRequest_thenErrorLogged() {
        acceptSeeded(httpError(500))

        assertErrorLogged("AddContact error")
    }

    @Test
    fun givenServerError_whenRejectContactRequest_thenErrorLogged() {
        rejectSeeded(httpError(500))

        assertErrorLogged("RejectContact error")
    }

    @Test
    fun givenAcceptHeld_whenAcceptContactRequest_thenInProgressThenIdle() =
        runTest {
            givenPendingMarta()
            val answer = ResponseGate()
            backend.respondTo("POST", "/contact/11/accept", ok().heldBy(answer))
            val viewModel = harness.contactViewModel()

            viewModel.actionState.test {
                assertThat(awaitItem()).isEqualTo(ActionState.Idle)

                viewModel.acceptContactRequest(marta)

                assertThat(awaitItem()).isEqualTo(ActionState.InProgress(ContactAction.Accept(marta)))
                assertThat(backend.awaitRequest().path).isEqualTo("/contact/11/accept")

                answer.release()

                assertThat(awaitItem()).isEqualTo(ActionState.Idle)
            }
        }

    @Test
    fun givenAcceptInFlight_whenAcceptAgain_thenOnlyOneRequest() {
        givenPendingMarta()
        val answer = ResponseGate()
        backend.respondTo("POST", "/contact/11/accept", ok().heldBy(answer))
        val viewModel = harness.contactViewModel()

        viewModel.acceptContactRequest(marta)
        assertThat(backend.awaitRequest().path).isEqualTo("/contact/11/accept")
        viewModel.acceptContactRequest(marta)
        answer.release()
        harness.awaitCallsFinished()

        assertThat(backend.requests.map { it.method to it.path }).containsExactly("POST" to "/contact/11/accept")
    }

    @Test
    fun givenAcceptFailed_whenRetry_thenAcceptSentAgainAndStored() {
        val viewModel = acceptSeeded(httpError(500))
        assertThat(viewModel.actionState.value).isEqualTo(ActionState.Failed(ContactAction.Accept(marta)))
        backend.respondTo("POST", "/contact/11/accept", ok())

        viewModel.onErrorHandled(retry = true)
        harness.awaitCallsFinished(count = 2)

        assertThat(backend.requests.map { it.method to it.path })
            .containsExactly("POST" to "/contact/11/accept", "POST" to "/contact/11/accept")
        assertThat(harness.storedFriends(3)).containsExactly(acceptedMarta)
        assertThat(viewModel.actionState.value).isEqualTo(ActionState.Idle)
    }

    @Test
    fun givenRejectFailed_whenRetry_thenRejectSentAgainAndRemoved() {
        val viewModel = rejectSeeded(httpError(500))
        assertThat(viewModel.actionState.value).isEqualTo(ActionState.Failed(ContactAction.Reject(marta)))
        backend.respondTo("POST", "/contact/11/reject", ok())

        viewModel.onErrorHandled(retry = true)
        harness.awaitCallsFinished(count = 2)

        assertThat(backend.requests.map { it.method to it.path })
            .containsExactly("POST" to "/contact/11/reject", "POST" to "/contact/11/reject")
        assertThat(harness.storedFriends(3)).isEmpty()
        assertThat(viewModel.actionState.value).isEqualTo(ActionState.Idle)
    }

    private fun assertErrorLogged(message: String) {
        val entry = logs.awaitError()
        assertThat(entry.message).isEqualTo(message)
        assertThat(entry.throwable).isNotNull()
    }

    private fun acceptSeeded(response: FakeResponse): ContactViewModel {
        givenPendingMarta()
        backend.respondTo("POST", "/contact/11/accept", response)
        val viewModel = harness.contactViewModel()
        viewModel.acceptContactRequest(marta)
        harness.awaitCallsFinished()
        return viewModel
    }

    private fun rejectSeeded(response: FakeResponse): ContactViewModel {
        givenPendingMarta()
        backend.respondTo("POST", "/contact/11/reject", response)
        val viewModel = harness.contactViewModel()
        viewModel.rejectContactRequest(marta)
        harness.awaitCallsFinished()
        return viewModel
    }

    private fun givenPendingMarta() {
        harness.givenLoggedInUser()
        harness.givenStoredFriends(3, marta.toEntity(3))
    }

    private fun acceptOutcome() {
        assertRequestSent("POST", "/contact/11/accept")
        assertThat(harness.storedFriends(3)).containsExactly(acceptedMarta)
    }

    private fun rejectOutcome() {
        assertRequestSent("POST", "/contact/11/reject")
        assertThat(harness.storedFriends(3)).isEmpty()
    }

    private fun assertRequestSent(
        method: String,
        path: String,
    ) {
        val request = backend.awaitRequest()
        assertThat(request.method).isEqualTo(method)
        assertThat(request.path).isEqualTo(path)
        assertThat(request.header("Authorization")).isEqualTo("token-123")
    }

    private fun assertStoredContactsUnchangedAndFailed(
        act: (FakeResponse) -> ContactViewModel,
        response: FakeResponse,
        expected: ActionState<ContactAction>,
    ) {
        harness.assertStoredContactsUnchangedAndFailed(
            seeded = listOf(marta.toEntity(3)),
            expected = expected,
            actionStateOf = { viewModel: ContactViewModel -> viewModel.actionState.value },
        ) { act(response) }
    }
}
