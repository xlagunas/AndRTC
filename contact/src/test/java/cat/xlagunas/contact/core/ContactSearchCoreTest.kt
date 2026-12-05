package cat.xlagunas.contact.core

import app.cash.turbine.TurbineTestContext
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import cat.xlagunas.contact.domain.Friend
import cat.xlagunas.contact.ui.ContactListState
import cat.xlagunas.contact.ui.ContactViewModel
import cat.xlagunas.test.utils.CoreTestRule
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

class ContactSearchCoreTest {
    @get:Rule
    val rule = CoreTestRule()

    @get:Rule
    val backend = FakeBackend()

    private lateinit var harness: ContactCoreHarness

    @Before
    fun setUp() {
        harness = ContactCoreHarness(backend, rule)
    }

    @After
    fun tearDown() {
        harness.close()
    }

    @Test
    fun givenMatches_whenSearch_thenRequestSentAndResultsMapped() =
        runTest {
            givenContacts()
            backend.respondTo("GET", "/contact/search/jordi", ok("contact/search_jordi.json"))
            val viewModel = harness.contactViewModel()

            viewModel.testSearch {
                viewModel.search("jordi")

                assertThat(awaitItem()).isEqualTo(ContactListState.Loading)
                assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordina)))
            }
            val request = backend.awaitRequest()
            assertThat(request.method).isEqualTo("GET")
            assertThat(request.path).isEqualTo("/contact/search/jordi")
            assertThat(request.header("Authorization")).isEqualTo("token-123")
        }

    @Test
    fun givenTermWithSpaceAndSlash_whenSearch_thenTermSentAsOneEncodedSegment() =
        runTest {
            givenContacts()
            backend.respondTo("GET", "/contact/search/.*", ok("contact/search_jordi.json"))
            val viewModel = harness.contactViewModel()

            viewModel.testSearch {
                viewModel.search("jo rdi/x")

                assertThat(awaitItem()).isEqualTo(ContactListState.Loading)
                assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordina)))
            }
            assertThat(backend.awaitRequest().path).isEqualTo("/contact/search/jo%20rdi%2Fx")
        }

    @Test
    fun givenContactWithoutUsername_whenSearch_thenFailure() =
        runTest {
            givenFailingSearch(okJson("""[{"id":12,"name":"Jordina","email":"jordina@example.com","status":"NONE"}]"""))

            assertSearchFails()
        }

    @Test
    fun givenUnknownStatus_whenSearch_thenFailure() =
        runTest {
            givenFailingSearch(
                okJson(
                    """[{"id":12,"username":"jordina","name":"Jordina","email":"jordina@example.com","status":"BLOCKED"}]""",
                ),
            )

            assertSearchFails()
        }

    @Test
    fun givenUnauthorized_whenSearch_thenFailure() =
        runTest {
            givenFailingSearch(httpError(401))

            assertSearchFails()
        }

    @Test
    fun givenForbidden_whenSearch_thenFailure() =
        runTest {
            givenFailingSearch(httpError(403))

            assertSearchFails()
        }

    @Test
    fun givenNotFound_whenSearch_thenFailure() =
        runTest {
            givenFailingSearch(httpError(404))

            assertSearchFails()
        }

    @Test
    fun givenServerError_whenSearch_thenFailure() =
        runTest {
            givenFailingSearch(httpError(500))

            assertSearchFails()
        }

    @Test
    fun givenDisconnect_whenSearch_thenFailure() =
        runTest {
            givenFailingSearch(disconnect())

            assertSearchFails()
        }

    @Test
    fun givenMalformedJson_whenSearch_thenFailure() =
        runTest {
            givenFailingSearch(malformedJson())

            assertSearchFails()
        }

    @Test
    fun givenSearchTerm_whenSearchedTwice_thenBackendReceivesTwoSearchRequests() =
        runTest {
            givenContacts()
            backend.respondTo("GET", "/contact/search/jordi", ok("contact/search_jordi.json"))
            val viewModel = harness.contactViewModel()

            viewModel.testSearch {
                viewModel.search("jordi")

                assertThat(awaitItem()).isEqualTo(ContactListState.Loading)
                assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordina)))

                viewModel.search("jordi")

                assertThat(awaitItem()).isEqualTo(ContactListState.Loading)
                assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordina)))
            }
            assertThat(backend.requests.map { it.path })
                .containsExactly("/contact/search/jordi", "/contact/search/jordi")
        }

    @Test
    fun givenFailedSearch_whenClearSearch_thenContactListShown() =
        runTest {
            givenFailingSearch(httpError(500))
            val viewModel = harness.contactViewModel()

            viewModel.testSearch {
                viewModel.search("jordi")
                assertThat(awaitItem()).isEqualTo(ContactListState.Loading)
                assertThat(awaitItem()).isInstanceOf(ContactListState.Error::class)

                viewModel.clearSearch()

                assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordi)))
            }
        }

    @Test
    fun givenSearchResults_whenSearchBlankQuery_thenContactListShown() =
        runTest {
            givenContacts()
            backend.respondTo("GET", "/contact/search/jordi", ok("contact/search_jordi.json"))
            val viewModel = harness.contactViewModel()

            viewModel.testSearch {
                viewModel.search("jordi")
                assertThat(awaitItem()).isEqualTo(ContactListState.Loading)
                assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordina)))

                viewModel.search("  ")

                assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordi)))
            }
            assertThat(backend.requests.map { it.path }).containsExactly("/contact/search/jordi")
        }

    @Test
    fun givenSearchResults_whenAddContact_thenResultShownAsRequested() =
        runTest {
            givenContacts()
            backend.respondTo("GET", "/contact/search/jordi", ok("contact/search_jordi.json"))
            backend.respondTo("PUT", "/contact/12", ok())
            val viewModel = harness.contactViewModel()

            viewModel.testSearch {
                viewModel.search("jordi")
                assertThat(awaitItem()).isEqualTo(ContactListState.Loading)
                assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordina)))

                viewModel.addContact(jordina)

                assertThat(awaitItem())
                    .isEqualTo(ContactListState.Loaded(listOf(jordina.copy(relationshipStatus = "REQUESTED"))))
            }
            assertThat(backend.requests.map { it.method to it.path })
                .containsExactly("GET" to "/contact/search/jordi", "PUT" to "/contact/12")
        }

    @Test
    fun givenSlowFirstSearch_whenSecondSearch_thenOnlySecondResultShown() =
        runTest {
            givenContacts()
            val firstAnswer = ResponseGate()
            val secondAnswer = ResponseGate()
            backend.respondTo("GET", "/contact/search/jor", httpError(500).heldBy(firstAnswer))
            backend.respondTo("GET", "/contact/search/jordi", ok("contact/search_jordi.json").heldBy(secondAnswer))
            val viewModel = harness.contactViewModel()

            viewModel.testSearch {
                viewModel.search("jor")
                assertThat(awaitItem()).isEqualTo(ContactListState.Loading)
                assertThat(backend.awaitRequest().path).isEqualTo("/contact/search/jor")
                // The second search keeps the state at Loading, so StateFlow emits nothing new for it.
                viewModel.search("jordi")
                assertThat(backend.awaitRequest().path).isEqualTo("/contact/search/jordi")

                // The first answer goes out first: had it not been dropped, Error would show before the results.
                firstAnswer.release()
                secondAnswer.release()

                assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordina)))
            }
        }

    /** Asserts the initial state and the stored contacts shown before any search, then runs [validate]. */
    private suspend fun ContactViewModel.testSearch(validate: suspend TurbineTestContext<ContactListState>.() -> Unit) {
        // The DAO emits synchronously under the test dispatchers, so StateFlow conflates the initial Loading.
        assertThat(contactList.value).isEqualTo(ContactListState.Loading)
        contactList.test {
            assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordi)))
            validate()
        }
    }

    private suspend fun assertSearchFails() {
        val viewModel = harness.contactViewModel()
        viewModel.testSearch {
            viewModel.search("jordi")

            assertThat(awaitItem()).isEqualTo(ContactListState.Loading)
            val error = awaitItem()
            assertThat(error).isInstanceOf(ContactListState.Error::class)
            assertThat((error as ContactListState.Error).cause).isNotNull()
        }
    }

    private fun givenContacts() {
        harness.givenLoggedInUser()
        harness.givenStoredFriends(3, jordi.toEntity(3))
        harness.givenValidCache()
    }

    private fun givenFailingSearch(response: FakeResponse) {
        givenContacts()
        backend.respondTo("GET", "/contact/search/jordi", response)
    }

    private fun okJson(body: String) = FakeResponse(code = 200, body = body, json = true)

    private companion object {
        val jordina = Friend(12, "jordina", "Jordina", null, "jordina@example.com", "NONE")
    }
}
