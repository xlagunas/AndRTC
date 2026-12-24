package cat.xlagunas.contact.core

import app.cash.turbine.TurbineTestContext
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.single
import cat.xlagunas.contact.domain.Friend
import cat.xlagunas.contact.ui.ActionState
import cat.xlagunas.contact.ui.add.AddContactAction
import cat.xlagunas.contact.ui.add.AddContactSearchState
import cat.xlagunas.contact.ui.add.AddContactViewModel
import cat.xlagunas.contact.ui.add.SearchResult
import cat.xlagunas.contact.ui.add.SearchResultStatus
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

class AddContactSearchCoreTest {
    private val rule = CoreTestRule()

    private val backend = FakeBackend()

    private val logs = LogRecorder()

    private lateinit var harness: ContactCoreHarness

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
    fun givenMatches_whenSearch_thenRequestSentAndResultsMapped() =
        coreTest {
            runTest {
                givenContacts()
                backend.respondTo("GET", "/contact/search/jordi", ok("contact/search_jordi.json"))
                val viewModel = harness.addContactViewModel()

                viewModel.testSearch {
                    viewModel.search("jordi")

                    assertThat(awaitItem()).isEqualTo(AddContactSearchState.Loading)
                    assertThat(awaitItem()).isEqualTo(jordinaResults)
                }
                val request = backend.awaitRequest()
                assertThat(request.method).isEqualTo("GET")
                assertThat(request.path).isEqualTo("/contact/search/jordi")
                assertThat(request.header("Authorization")).isEqualTo("token-123")
            }
        }

    @Test
    fun givenTermWithSpaceAndSlash_whenSearch_thenTermSentAsOneEncodedSegment() =
        coreTest {
            runTest {
                givenContacts()
                backend.respondTo("GET", "/contact/search/.*", ok("contact/search_jordi.json"))
                val viewModel = harness.addContactViewModel()

                viewModel.testSearch {
                    viewModel.search("jo rdi/x")

                    assertThat(awaitItem()).isEqualTo(AddContactSearchState.Loading)
                    assertThat(awaitItem()).isEqualTo(jordinaResults)
                }
                assertThat(backend.awaitRequest().path).isEqualTo("/contact/search/jo%20rdi%2Fx")
            }
        }

    @Test
    fun givenContactWithoutUsername_whenSearch_thenFailure() =
        coreTest {
            runTest {
                givenFailingSearch(okJson("""[{"id":12,"name":"Jordina","email":"jordina@example.com","status":"NONE"}]"""))

                assertSearchFails()
            }
        }

    @Test
    fun givenUnknownStatus_whenSearch_thenFailure() =
        coreTest {
            runTest {
                givenFailingSearch(
                    okJson(
                        """[{"id":12,"username":"jordina","name":"Jordina","email":"jordina@example.com","status":"BLOCKED"}]""",
                    ),
                )

                assertSearchFails()
            }
        }

    @Test
    fun givenUnauthorized_whenSearch_thenFailure() =
        coreTest {
            runTest {
                givenFailingSearch(httpError(401))

                assertSearchFails()
            }
        }

    @Test
    fun givenForbidden_whenSearch_thenFailure() =
        coreTest {
            runTest {
                givenFailingSearch(httpError(403))

                assertSearchFails()
            }
        }

    @Test
    fun givenNotFound_whenSearch_thenFailure() =
        coreTest {
            runTest {
                givenFailingSearch(httpError(404))

                assertSearchFails()
            }
        }

    @Test
    fun givenServerError_whenSearch_thenFailure() =
        coreTest {
            runTest {
                givenFailingSearch(httpError(500))

                assertSearchFails()
            }
        }

    @Test
    fun givenDisconnect_whenSearch_thenFailure() =
        coreTest {
            runTest {
                givenFailingSearch(disconnect())

                assertSearchFails()
            }
        }

    @Test
    fun givenMalformedJson_whenSearch_thenFailure() =
        coreTest {
            runTest {
                givenFailingSearch(malformedJson())

                assertSearchFails()
            }
        }

    @Test
    fun givenSearchTerm_whenSearchedTwice_thenBackendReceivesTwoSearchRequests() =
        coreTest {
            runTest {
                givenContacts()
                backend.respondTo("GET", "/contact/search/jordi", ok("contact/search_jordi.json"))
                val viewModel = harness.addContactViewModel()

                viewModel.testSearch {
                    viewModel.search("jordi")

                    assertThat(awaitItem()).isEqualTo(AddContactSearchState.Loading)
                    assertThat(awaitItem()).isEqualTo(jordinaResults)

                    viewModel.search("jordi")

                    assertThat(awaitItem()).isEqualTo(AddContactSearchState.Loading)
                    assertThat(awaitItem()).isEqualTo(jordinaResults)
                }
                assertThat(backend.requests.map { it.path })
                    .containsExactly("/contact/search/jordi", "/contact/search/jordi")
            }
        }

    @Test
    fun givenFailedSearch_whenQueryCleared_thenIdle() =
        coreTest {
            runTest {
                givenFailingSearch(httpError(500))
                val viewModel = harness.addContactViewModel()

                viewModel.testSearch {
                    viewModel.search("jordi")
                    assertThat(awaitItem()).isEqualTo(AddContactSearchState.Loading)
                    assertThat(awaitItem()).isEqualTo(AddContactSearchState.Idle)

                    viewModel.onQueryChange("")

                    expectNoEvents()
                    assertThat(viewModel.searchState.value).isEqualTo(AddContactSearchState.Idle)
                    assertThat(viewModel.query.value).isEqualTo("")
                }
            }
        }

    @Test
    fun givenSearchResults_whenQueryCleared_thenIdleWithoutRequest() =
        coreTest {
            runTest {
                givenContacts()
                backend.respondTo("GET", "/contact/search/jordi", ok("contact/search_jordi.json"))
                val viewModel = harness.addContactViewModel()

                viewModel.testSearch {
                    viewModel.search("jordi")
                    assertThat(awaitItem()).isEqualTo(AddContactSearchState.Loading)
                    assertThat(awaitItem()).isEqualTo(jordinaResults)

                    viewModel.onQueryChange("  ")

                    assertThat(awaitItem()).isEqualTo(AddContactSearchState.Idle)
                }
                assertThat(backend.requests.map { it.path }).containsExactly("/contact/search/jordi")
            }
        }

    @Test
    fun givenSearchResults_whenAddContact_thenResultShownAsSent() =
        coreTest {
            runTest {
                givenContacts()
                backend.respondTo("GET", "/contact/search/jordi", ok("contact/search_jordi.json"))
                backend.respondTo("PUT", "/contact/12", ok())
                val viewModel = harness.addContactViewModel()

                viewModel.testSearch {
                    viewModel.search("jordi")
                    assertThat(awaitItem()).isEqualTo(AddContactSearchState.Loading)
                    assertThat(awaitItem()).isEqualTo(jordinaResults)

                    viewModel.addContact(jordina)

                    assertThat(awaitItem()).isEqualTo(
                        AddContactSearchState.Results(
                            listOf(SearchResult(jordina.copy(relationshipStatus = "REQUESTED"), SearchResultStatus.Sent)),
                        ),
                    )
                }
                assertThat(backend.requests.map { it.method to it.path })
                    .containsExactly("GET" to "/contact/search/jordi", "PUT" to "/contact/12")
            }
        }

    @Test
    fun givenStoredAcceptedFriend_whenSearchFindsThem_thenAlreadyContact() =
        coreTest {
            runTest {
                givenContacts()
                backend.respondTo("GET", "/contact/search/jordi", ok("contact/contact_list.json"))
                val viewModel = harness.addContactViewModel()

                viewModel.testSearch {
                    viewModel.search("jordi")
                    assertThat(awaitItem()).isEqualTo(AddContactSearchState.Loading)

                    val results = awaitItem()

                    assertThat(results).isInstanceOf(AddContactSearchState.Results::class)
                    assertThat((results as AddContactSearchState.Results).results.filter { it.friend.friendId == 10L })
                        .single()
                        .transform { it.status }
                        .isEqualTo(SearchResultStatus.AlreadyContact)
                }
            }
        }

    @Test
    fun givenBlankQuery_whenSearch_thenNoRequest() =
        coreTest {
            runTest {
                givenContacts()
                val viewModel = harness.addContactViewModel()

                viewModel.testSearch {
                    viewModel.onQueryChange("  ")
                    viewModel.search()

                    expectNoEvents()
                    assertThat(viewModel.searchState.value).isEqualTo(AddContactSearchState.Idle)
                }
                backend.awaitIdle()
                assertThat(backend.requests).isEmpty()
            }
        }

    @Test
    fun givenSearchFailed_whenRetry_thenSearchSentAgainAndResultsShown() =
        coreTest {
            runTest {
                givenFailingSearch(httpError(500))
                val viewModel = harness.addContactViewModel()

                viewModel.testSearch {
                    viewModel.search("jordi")
                    assertThat(awaitItem()).isEqualTo(AddContactSearchState.Loading)
                    assertThat(awaitItem()).isEqualTo(AddContactSearchState.Idle)
                    assertThat(viewModel.actionState.value).isFailedWith(AddContactAction.Search("jordi"))
                    backend.respondTo("GET", "/contact/search/jordi", ok("contact/search_jordi.json"))

                    viewModel.onErrorHandled(retry = true)

                    assertThat(awaitItem()).isEqualTo(AddContactSearchState.Loading)
                    assertThat(awaitItem()).isEqualTo(jordinaResults)
                }
                assertThat(backend.requests.map { it.path })
                    .containsExactly("/contact/search/jordi", "/contact/search/jordi")
                assertThat(viewModel.actionState.value).isEqualTo(ActionState.Idle)
            }
        }

    @Test
    fun givenSearchFailed_whenErrorDismissed_thenIdleWithoutNewRequest() =
        coreTest {
            runTest {
                givenFailingSearch(httpError(500))
                val viewModel = harness.addContactViewModel()

                viewModel.testSearch {
                    viewModel.search("jordi")
                    assertThat(awaitItem()).isEqualTo(AddContactSearchState.Loading)
                    assertThat(awaitItem()).isEqualTo(AddContactSearchState.Idle)

                    viewModel.onErrorHandled(retry = false)

                    expectNoEvents()
                }
                backend.awaitIdle()
                assertThat(viewModel.actionState.value).isEqualTo(ActionState.Idle)
                assertThat(backend.requests.map { it.path }).containsExactly("/contact/search/jordi")
            }
        }

    @Test
    fun givenResultsAndFailure_whenSheetDismissed_thenQueryResultsAndErrorCleared() =
        coreTest {
            runTest {
                givenContacts()
                backend.respondTo("GET", "/contact/search/jordi", ok("contact/search_jordi.json"))
                backend.respondTo("PUT", "/contact/12", httpError(500))
                val viewModel = harness.addContactViewModel()

                viewModel.testSearch {
                    viewModel.search("jordi")
                    assertThat(awaitItem()).isEqualTo(AddContactSearchState.Loading)
                    assertThat(awaitItem()).isEqualTo(jordinaResults)
                    viewModel.addContact(jordina)
                    harness.awaitCallsFinished(count = 2)
                    assertThat(viewModel.actionState.value).isFailedWith(AddContactAction.Add(jordina))

                    viewModel.onSheetDismissed()

                    assertThat(awaitItem()).isEqualTo(AddContactSearchState.Idle)
                    assertThat(viewModel.query.value).isEqualTo("")
                    assertThat(viewModel.actionState.value).isEqualTo(ActionState.Idle)
                }
            }
        }

    @Test
    fun givenAddInFlight_whenSearchFails_thenAddStaysInProgress() =
        coreTest {
            runTest {
                givenFailingSearch(httpError(500))
                val answer = ResponseGate()
                backend.respondTo("PUT", "/contact/12", ok().heldBy(answer))
                val viewModel = harness.addContactViewModel()

                viewModel.testSearch {
                    viewModel.addContact(jordina)
                    assertThat(backend.awaitRequest().path).isEqualTo("/contact/12")
                    viewModel.search("jordi")
                    assertThat(awaitItem()).isEqualTo(AddContactSearchState.Loading)
                    assertThat(awaitItem()).isEqualTo(AddContactSearchState.Idle)

                    assertThat(viewModel.actionState.value).isEqualTo(ActionState.InProgress(AddContactAction.Add(jordina)))
                    answer.release()
                }
                harness.awaitCallsFinished(count = 2)
                assertThat(viewModel.actionState.value).isEqualTo(ActionState.Idle)
            }
        }

    @Test
    fun givenSlowFirstSearch_whenSecondSearch_thenOnlySecondResultShown() =
        coreTest {
            runTest {
                givenContacts()
                val firstAnswer = ResponseGate()
                val secondAnswer = ResponseGate()
                backend.respondTo("GET", "/contact/search/jor", httpError(500).heldBy(firstAnswer))
                backend.respondTo("GET", "/contact/search/jordi", ok("contact/search_jordi.json").heldBy(secondAnswer))
                val viewModel = harness.addContactViewModel()

                viewModel.testSearch {
                    viewModel.search("jor")
                    assertThat(awaitItem()).isEqualTo(AddContactSearchState.Loading)
                    assertThat(backend.awaitRequest().path).isEqualTo("/contact/search/jor")
                    // The second search keeps the state at Loading, so StateFlow emits nothing new for it.
                    viewModel.search("jordi")
                    assertThat(backend.awaitRequest().path).isEqualTo("/contact/search/jordi")

                    // The first answer goes out first: had it not been dropped, Idle would show before the results.
                    firstAnswer.release()
                    secondAnswer.release()

                    assertThat(awaitItem()).isEqualTo(jordinaResults)
                }
                assertThat(viewModel.actionState.value).isEqualTo(ActionState.Idle)
            }
        }

    /** Asserts the sheet starts [AddContactSearchState.Idle], then runs [validate] while collecting the search state. */
    private suspend fun AddContactViewModel.testSearch(validate: suspend TurbineTestContext<AddContactSearchState>.() -> Unit) {
        searchState.test {
            assertThat(awaitItem()).isEqualTo(AddContactSearchState.Idle)
            validate()
        }
    }

    /** Types [query] and submits it, as the sheet's search field does. */
    private fun AddContactViewModel.search(query: String) {
        onQueryChange(query)
        search()
    }

    private suspend fun assertSearchFails() {
        val viewModel = harness.addContactViewModel()
        viewModel.testSearch {
            viewModel.search("jordi")

            assertThat(awaitItem()).isEqualTo(AddContactSearchState.Loading)
            assertThat(awaitItem()).isEqualTo(AddContactSearchState.Idle)
            assertThat(viewModel.actionState.value).isFailedWith(AddContactAction.Search("jordi"))
        }
        val entry = logs.awaitError()
        assertThat(entry.message).isEqualTo("Error searching contacts")
        assertThat(entry.throwable).isNotNull()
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
        val jordinaResults = AddContactSearchState.Results(listOf(SearchResult(jordina, SearchResultStatus.Add)))
    }
}
