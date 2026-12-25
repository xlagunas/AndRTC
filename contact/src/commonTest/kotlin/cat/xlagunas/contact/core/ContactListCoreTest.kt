package cat.xlagunas.contact.core

import app.cash.turbine.TurbineTestContext
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import cat.xlagunas.contact.data.ContactCacheImpl.Companion.MAX_VALID_CACHE_MILLIS
import cat.xlagunas.contact.domain.Friend
import cat.xlagunas.contact.ui.ActionState
import cat.xlagunas.contact.ui.ContactListState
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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class ContactListCoreTest {
    private val rule = CoreTestRule()

    private val backend = FakeBackend()

    private val logs = LogRecorder()

    /** Holds the answer to the first refresh until [awaitLoadingThenAnswer] has seen the loading state. */
    private val refreshAnswer = ResponseGate()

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
    fun givenExpiredCache_whenObservingContacts_thenFetchesStoresAndEmitsFriends() =
        coreTest {
            runTest {
                harness.givenLoggedInUser()
                backend.respondTo("GET", "/contact/list", ok("contact/contact_list.json").heldBy(refreshAnswer))

                val viewModel = harness.contactViewModel()
                viewModel.contactList.test {
                    awaitLoadingThenAnswer()
                    assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordi, marta)))
                }
                assertThat(viewModel.actionState.value).isEqualTo(ActionState.Idle)
                val request = backend.awaitRequest()
                assertThat(request.method).isEqualTo("GET")
                assertThat(request.path).isEqualTo("/contact/list")
                assertThat(request.header("Authorization")).isEqualTo("token-123")
                assertThat(harness.storedFriends(3).map { it.friendId to it.relationShipStatus })
                    .containsExactly(10L to "ACCEPTED", 11L to "PENDING")
                assertThat(harness.cacheTimestamp()).isEqualTo(harness.time.now)
            }
        }

    @Test
    fun givenValidCache_whenObservingContacts_thenEmitsStoredFriendsWithoutRequest() =
        coreTest {
            runTest {
                harness.givenLoggedInUser()
                harness.givenStoredFriends(3, jordi.toEntity(3))
                harness.givenValidCache()

                val viewModel = harness.contactViewModel()
                val contactList = viewModel.contactList
                // The DAO emits synchronously under the test dispatchers, so StateFlow conflates the initial Loading.
                assertThat(contactList.value).isEqualTo(ContactListState.Loading)
                contactList.test {
                    assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordi)))
                }
                assertThat(viewModel.actionState.value).isEqualTo(ActionState.Idle)
                assertThat(backend.requests).isEmpty()
            }
        }

    @Test
    fun givenCacheExactlyOneHourOld_whenObservingContacts_thenNoRequest() =
        coreTest {
            runTest {
                harness.givenLoggedInUser()
                harness.givenStoredFriends(3, jordi.toEntity(3))
                harness.givenCacheTimestamp(harness.time.now - MAX_VALID_CACHE_MILLIS)

                val contactList = harness.contactViewModel().contactList
                // The DAO emits synchronously under the test dispatchers, so StateFlow conflates the initial Loading.
                assertThat(contactList.value).isEqualTo(ContactListState.Loading)
                contactList.test {
                    assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordi)))
                }
                assertThat(backend.requests).isEmpty()
            }
        }

    @Test
    fun givenCacheOneHourAndOneMsOld_whenObservingContacts_thenRefreshes() =
        coreTest {
            runTest {
                harness.givenLoggedInUser()
                harness.givenStoredFriends(3, jordi.toEntity(3))
                harness.givenCacheTimestamp(harness.time.now - MAX_VALID_CACHE_MILLIS - 1)
                backend.respondTo("GET", "/contact/list", ok("contact/contact_list.json").heldBy(refreshAnswer))

                harness.contactViewModel().contactList.test {
                    awaitLoadingThenAnswer()
                    assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordi, marta)))
                }
                assertThat(backend.requests.map { it.path }).containsExactly("/contact/list")
            }
        }

    @Test
    fun givenTwoUsers_whenCurrentUserChanges_thenOtherUsersFriendsEmitted() =
        coreTest {
            runTest {
                harness.givenLoggedInUser()
                harness.givenUser(4, "pau")
                harness.givenStoredFriends(3, jordi.toEntity(3))
                harness.givenStoredFriends(4, marta.toEntity(4))
                harness.givenValidCache()

                val contactList = harness.contactViewModel().contactList
                // The DAO emits synchronously under the test dispatchers, so StateFlow conflates the initial Loading.
                assertThat(contactList.value).isEqualTo(ContactListState.Loading)
                contactList.test {
                    assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordi)))

                    harness.dataStore.updateCurrentUserId(4)

                    assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(marta)))
                }
            }
        }

    @Test
    fun givenStoredContactsAndExpiredCache_whenRefreshDisconnects_thenStoredContactsEmittedAndRefreshFailed() =
        coreTest {
            runTest {
                harness.givenLoggedInUser()
                harness.givenStoredFriends(3, jordi.toEntity(3))
                harness.givenExpiredCache()
                backend.respondTo("GET", "/contact/list", disconnect().heldBy(refreshAnswer))

                val viewModel = harness.contactViewModel()
                viewModel.contactList.test {
                    awaitLoadingThenAnswer()
                    assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordi)))
                    assertThat(viewModel.actionState.value).isFailedWith(ContactAction.Refresh)
                }
                assertThat(harness.cacheTimestamp()).isNull()
            }
        }

    @Test
    fun givenRefreshFailed_whenUserSwitches_thenNewUsersContactsEmitted() =
        coreTest {
            runTest {
                harness.givenLoggedInUser()
                harness.givenUser(4, "pau")
                harness.givenStoredFriends(3, jordi.toEntity(3))
                harness.givenStoredFriends(4, marta.toEntity(4))
                harness.givenExpiredCache()
                backend.respondTo("GET", "/contact/list", httpError(500).heldBy(refreshAnswer))

                harness.contactViewModel().contactList.test {
                    awaitLoadingThenAnswer()
                    assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordi)))

                    harness.dataStore.updateCurrentUserId(4)

                    assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(marta)))
                }
            }
        }

    @Test
    fun givenUnauthorized_whenRefreshingContacts_thenStoredContactsEmittedAndRefreshFailed() =
        coreTest {
            runTest {
                givenStoredJordiAndFailingRefresh(httpError(401))

                assertStoredJordiShownAfterFailedRefresh()
            }
        }

    @Test
    fun givenForbidden_whenRefreshingContacts_thenStoredContactsEmittedAndRefreshFailed() =
        coreTest {
            runTest {
                givenStoredJordiAndFailingRefresh(httpError(403))

                assertStoredJordiShownAfterFailedRefresh()
            }
        }

    @Test
    fun givenNotFound_whenRefreshingContacts_thenStoredContactsEmittedAndRefreshFailed() =
        coreTest {
            runTest {
                givenStoredJordiAndFailingRefresh(httpError(404))

                assertStoredJordiShownAfterFailedRefresh()
            }
        }

    @Test
    fun givenServerError_whenRefreshingContacts_thenStoredContactsEmittedAndRefreshFailed() =
        coreTest {
            runTest {
                givenStoredJordiAndFailingRefresh(httpError(500))

                assertStoredJordiShownAfterFailedRefresh()
            }
        }

    @Test
    fun givenMalformedJson_whenRefreshingContacts_thenStoredContactsEmittedAndRefreshFailed() =
        coreTest {
            runTest {
                givenStoredJordiAndFailingRefresh(malformedJson())

                assertStoredJordiShownAfterFailedRefresh()
            }
        }

    @Test
    fun givenContactWithoutUsername_whenRefreshingContacts_thenStoredContactsEmittedAndRefreshFailed() =
        coreTest {
            runTest {
                givenStoredJordiAndFailingRefresh(
                    okJson("""[{"id":12,"name":"Jordina","email":"jordina@example.com","status":"NONE"}]"""),
                )

                assertStoredJordiShownAfterFailedRefresh()
            }
        }

    @Test
    fun givenUnknownStatus_whenRefreshingContacts_thenStoredContactsEmittedAndRefreshFailed() =
        coreTest {
            runTest {
                givenStoredJordiAndFailingRefresh(
                    okJson(
                        """[{"id":12,"username":"jordina","name":"Jordina","email":"jordina@example.com","status":"BLOCKED"}]""",
                    ),
                )

                assertStoredJordiShownAfterFailedRefresh()
            }
        }

    @Test
    fun givenNoStoredContacts_whenRefreshFails_thenEmptyListEmittedAndRefreshFailed() =
        coreTest {
            runTest {
                harness.givenLoggedInUser()
                harness.givenExpiredCache()
                backend.respondTo("GET", "/contact/list", httpError(500).heldBy(refreshAnswer))

                val viewModel = harness.contactViewModel()
                viewModel.contactList.test {
                    awaitLoadingThenAnswer()
                    assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(emptyList<Friend>()))
                    assertThat(viewModel.actionState.value).isFailedWith(ContactAction.Refresh)
                }
                assertThat(harness.cacheTimestamp()).isNull()
            }
        }

    @Test
    fun givenStoredContactsAndBackendReturnsEmptyList_whenCacheExpired_thenEmptyListEmitted() =
        coreTest {
            runTest {
                harness.givenLoggedInUser()
                harness.givenStoredFriends(3, jordi.toEntity(3))
                harness.givenExpiredCache()
                backend.respondTo("GET", "/contact/list", ok("contact/contact_list_empty.json").heldBy(refreshAnswer))

                harness.contactViewModel().contactList.test {
                    awaitLoadingThenAnswer()
                    assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(emptyList<Friend>()))
                }
                assertThat(harness.storedFriends(3)).isEmpty()
            }
        }

    @Test
    fun givenValidCacheOlderThanNow_whenObservingContacts_thenCacheTimestampKept() =
        coreTest {
            runTest {
                harness.givenLoggedInUser()
                harness.givenStoredFriends(3, jordi.toEntity(3))
                harness.givenCacheTimestamp(harness.time.now - 1_000)

                val contactList = harness.contactViewModel().contactList
                // The DAO emits synchronously under the test dispatchers, so StateFlow conflates the initial Loading.
                assertThat(contactList.value).isEqualTo(ContactListState.Loading)
                contactList.test {
                    assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordi)))
                }
                assertThat(harness.cacheTimestamp()).isEqualTo(harness.time.now - 1_000)
                assertThat(backend.requests).isEmpty()
            }
        }

    @Test
    fun givenDatabaseClosed_whenObservingContacts_thenFailureEmitted() =
        coreTest {
            runTest {
                harness.givenLoggedInUser()
                harness.givenValidCache()
                harness.driver.close()

                val contactList = harness.contactViewModel().contactList
                // The DAO emits synchronously under the test dispatchers, so StateFlow conflates the initial Loading.
                assertThat(contactList.value).isEqualTo(ContactListState.Loading)
                contactList.test {
                    val error = awaitItem()
                    assertThat(error).isInstanceOf(ContactListState.Error::class)
                    assertThat((error as ContactListState.Error).cause).isNotNull()
                }
                val error = logs.awaitError()
                assertThat(error.message).isEqualTo("Error observing contacts")
                assertThat(error.throwable).isNotNull()
            }
        }

    @Test
    fun givenObservingContacts_whenContactListRefreshedByOtherWriter_thenNewListEmitted() =
        coreTest {
            runTest {
                harness.givenLoggedInUser()
                harness.givenStoredFriends(3, jordi.toEntity(3))
                harness.givenValidCache()

                val contactList = harness.contactViewModel().contactList
                // The DAO emits synchronously under the test dispatchers, so StateFlow conflates the initial Loading.
                assertThat(contactList.value).isEqualTo(ContactListState.Loading)
                contactList.test {
                    assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordi)))

                    harness.givenStoredFriends(3, marta.toEntity(3))

                    assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordi, marta)))
                }
            }
        }

    @Test
    fun givenRefreshFailed_whenRetry_thenContactsFetchedStoredAndIdle() =
        coreTest {
            runTest {
                harness.givenLoggedInUser()
                harness.givenExpiredCache()
                backend.respondTo("GET", "/contact/list", httpError(500).heldBy(refreshAnswer))
                val viewModel = harness.contactViewModel()

                viewModel.contactList.test {
                    awaitLoadingThenAnswer()
                    assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(emptyList<Friend>()))
                    assertThat(viewModel.actionState.value).isFailedWith(ContactAction.Refresh)
                    val answer = ResponseGate()
                    backend.respondTo("GET", "/contact/list", ok("contact/contact_list.json").heldBy(answer))

                    viewModel.onErrorHandled(retry = true)

                    assertThat(viewModel.actionState.value).isEqualTo(ActionState.InProgress(ContactAction.Refresh))
                    answer.release()
                    assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordi, marta)))
                }
                harness.awaitCallsFinished(count = 2)
                assertThat(viewModel.actionState.value).isEqualTo(ActionState.Idle)
                assertThat(backend.requests.map { it.path }).containsExactly("/contact/list", "/contact/list")
                assertThat(harness.cacheTimestamp()).isNotNull()
            }
        }

    @Test
    fun givenRefreshFailed_whenRetryFailsAgain_thenFailedAgainAsANewFailure() =
        coreTest {
            runTest {
                givenStoredJordiAndFailingRefresh(httpError(500))
                val viewModel = harness.contactViewModel()

                viewModel.contactList.test {
                    awaitLoadingThenAnswer()
                    assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordi)))
                    val firstFailure = viewModel.actionState.value

                    viewModel.onErrorHandled(retry = true)
                    harness.awaitCallsFinished(count = 2)
                    assertThat(viewModel.actionState.value).isNotEqualTo(firstFailure)
                }
                assertThat(viewModel.actionState.value).isFailedWith(ContactAction.Refresh)
                assertThat(backend.requests.map { it.path }).containsExactly("/contact/list", "/contact/list")
            }
        }

    @Test
    fun givenRefreshFailed_whenErrorDismissed_thenIdleWithoutRequest() =
        coreTest {
            runTest {
                givenStoredJordiAndFailingRefresh(httpError(500))
                val viewModel = harness.contactViewModel()

                viewModel.contactList.test {
                    awaitLoadingThenAnswer()
                    assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordi)))

                    viewModel.onErrorHandled(retry = false)
                }
                harness.awaitCallsFinished()
                assertThat(viewModel.actionState.value).isEqualTo(ActionState.Idle)
                assertThat(backend.requests.map { it.path }).containsExactly("/contact/list")
            }
        }

    /** You covers the contacts for a while. By then the cache has expired too, and the server is slow. */
    @Test
    fun givenContactsShown_whenShownAgainLater_thenTheyStayWhileRefreshing() =
        coreTest {
            runTest {
                harness.givenLoggedInUser()
                harness.givenExpiredCache()
                backend.respondTo("GET", "/contact/list", ok("contact/contact_list.json").heldBy(refreshAnswer))
                val viewModel = harness.contactViewModel()
                viewModel.contactList.test {
                    awaitLoadingThenAnswer()
                    assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordi, marta)))
                }
                backend.awaitRequest()
                harness.awaitCallsFinished()
                rule.testDispatcher.scheduler.advanceTimeBy(6.seconds)
                harness.time.now += MAX_VALID_CACHE_MILLIS + 1
                val answer = ResponseGate()
                backend.respondTo("GET", "/contact/list", ok("contact/contact_list.json").heldBy(answer))

                viewModel.contactList.test {
                    assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordi, marta)))
                    backend.awaitRequest()
                    expectNoEvents()
                    answer.release()
                }
                harness.awaitCallsFinished(count = 2)
            }
        }

    /**
     * Asserts [ContactListState.Loading] and only then lets the refresh answer go out. The answer arrives on another
     * thread, so without the gate it could replace Loading before Turbine collects it (StateFlow keeps only the latest value).
     */
    private suspend fun TurbineTestContext<ContactListState>.awaitLoadingThenAnswer() {
        assertThat(awaitItem()).isEqualTo(ContactListState.Loading)
        refreshAnswer.release()
    }

    private suspend fun assertStoredJordiShownAfterFailedRefresh() {
        val viewModel = harness.contactViewModel()
        viewModel.contactList.test {
            awaitLoadingThenAnswer()
            assertThat(awaitItem()).isEqualTo(ContactListState.Loaded(listOf(jordi)))
            assertThat(viewModel.actionState.value).isFailedWith(ContactAction.Refresh)
        }
        assertThat(harness.cacheTimestamp()).isNull()
        assertThat(backend.requests.map { it.path }).containsExactly("/contact/list")
    }

    private fun givenStoredJordiAndFailingRefresh(response: FakeResponse) {
        harness.givenLoggedInUser()
        harness.givenStoredFriends(3, jordi.toEntity(3))
        harness.givenExpiredCache()
        backend.respondTo("GET", "/contact/list", response.heldBy(refreshAnswer))
    }

    private fun okJson(body: String) = FakeResponse(code = 200, body = body, json = true)
}
