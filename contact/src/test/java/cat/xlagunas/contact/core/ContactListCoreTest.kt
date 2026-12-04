package cat.xlagunas.contact.core

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import assertk.assertions.single
import cat.xlagunas.contact.data.ContactCacheImpl.Companion.MAX_VALID_CACHE_MILLIS
import cat.xlagunas.contact.domain.Friend
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.LogRecorder
import cat.xlagunas.test.utils.http.FakeBackend
import cat.xlagunas.test.utils.http.FakeResponse
import cat.xlagunas.test.utils.http.disconnect
import cat.xlagunas.test.utils.http.httpError
import cat.xlagunas.test.utils.http.malformedJson
import cat.xlagunas.test.utils.http.ok
import cat.xlagunas.test.utils.recordStates
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ContactListCoreTest {
    @get:Rule
    val rule = CoreTestRule()

    @get:Rule
    val backend = FakeBackend()

    @get:Rule
    val logs = LogRecorder()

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
    fun givenExpiredCache_whenObservingContacts_thenFetchesStoresAndEmitsFriends() {
        harness.givenLoggedInUser()
        backend.respondTo("GET", "/contact/list", ok("contact/contact_list.json"))

        val states = recordStates(harness.contactViewModel().contacts)

        assertThat(states.awaitCount(1)).containsExactly(Result.success(listOf(jordi, marta)))
        val request = backend.awaitRequest()
        assertThat(request.method).isEqualTo("GET")
        assertThat(request.path).isEqualTo("/contact/list")
        assertThat(request.header("Authorization")).isEqualTo("token-123")
        assertThat(harness.storedFriends(3).map { it.friendId to it.relationShipStatus })
            .containsExactly(10L to "ACCEPTED", 11L to "PENDING")
        assertThat(harness.cacheTimestamp()).isEqualTo(harness.time.now)
    }

    @Test
    fun givenValidCache_whenObservingContacts_thenEmitsStoredFriendsWithoutRequest() {
        harness.givenLoggedInUser()
        harness.givenStoredFriends(3, jordi.toEntity(3))
        harness.givenValidCache()

        val states = recordStates(harness.contactViewModel().contacts)

        assertThat(states.awaitCount(1)).containsExactly(Result.success(listOf(jordi)))
        assertThat(backend.requests).isEmpty()
    }

    @Test
    fun givenCacheExactlyOneHourOld_whenObservingContacts_thenNoRequest() {
        harness.givenLoggedInUser()
        harness.givenStoredFriends(3, jordi.toEntity(3))
        harness.givenCacheTimestamp(harness.time.now - MAX_VALID_CACHE_MILLIS)

        val states = recordStates(harness.contactViewModel().contacts)

        assertThat(states.awaitCount(1)).containsExactly(Result.success(listOf(jordi)))
        assertThat(backend.requests).isEmpty()
    }

    @Test
    fun givenCacheOneHourAndOneMsOld_whenObservingContacts_thenRefreshes() {
        harness.givenLoggedInUser()
        harness.givenStoredFriends(3, jordi.toEntity(3))
        harness.givenCacheTimestamp(harness.time.now - MAX_VALID_CACHE_MILLIS - 1)
        backend.respondTo("GET", "/contact/list", ok("contact/contact_list.json"))

        val states = recordStates(harness.contactViewModel().contacts)

        assertThat(states.awaitCount(1)).containsExactly(Result.success(listOf(jordi, marta)))
        assertThat(backend.requests.map { it.path }).containsExactly("/contact/list")
    }

    @Test
    fun givenTwoUsers_whenCurrentUserChanges_thenOtherUsersFriendsEmitted() {
        harness.givenLoggedInUser()
        harness.givenUser(4, "pau")
        harness.givenStoredFriends(3, jordi.toEntity(3))
        harness.givenStoredFriends(4, marta.toEntity(4))
        harness.givenValidCache()

        val states = recordStates(harness.contactViewModel().contacts)
        states.awaitCount(1)
        harness.dataStore.updateCurrentUserId(4)

        assertThat(states.awaitCount(2))
            .containsExactly(Result.success(listOf(jordi)), Result.success(listOf(marta)))
    }

    @Test
    fun givenStoredContactsAndExpiredCache_whenRefreshDisconnects_thenStoredContactsEmitted() {
        harness.givenLoggedInUser()
        harness.givenStoredFriends(3, jordi.toEntity(3))
        harness.givenExpiredCache()
        backend.respondTo("GET", "/contact/list", disconnect())

        val states = recordStates(harness.contactViewModel().contacts)

        assertThat(states.awaitCount(1)).containsExactly(Result.success(listOf(jordi)))
        assertThat(harness.cacheTimestamp()).isNull()
    }

    @Test
    fun givenRefreshFailed_whenUserSwitches_thenNewUsersContactsEmitted() {
        harness.givenLoggedInUser()
        harness.givenUser(4, "pau")
        harness.givenStoredFriends(3, jordi.toEntity(3))
        harness.givenStoredFriends(4, marta.toEntity(4))
        harness.givenExpiredCache()
        backend.respondTo("GET", "/contact/list", httpError(500))

        val states = recordStates(harness.contactViewModel().contacts)
        states.awaitCount(1)
        harness.dataStore.updateCurrentUserId(4)

        assertThat(states.awaitCount(2))
            .containsExactly(Result.success(listOf(jordi)), Result.success(listOf(marta)))
    }

    @Test
    fun givenUnauthorized_whenRefreshingContacts_thenStoredContactsEmitted() {
        givenStoredJordiAndFailingRefresh(httpError(401))

        val states = recordStates(harness.contactViewModel().contacts)

        assertThat(states.awaitCount(1)).containsExactly(Result.success(listOf(jordi)))
        assertThat(harness.cacheTimestamp()).isNull()
        assertThat(backend.requests.map { it.path }).containsExactly("/contact/list")
    }

    @Test
    fun givenForbidden_whenRefreshingContacts_thenStoredContactsEmitted() {
        givenStoredJordiAndFailingRefresh(httpError(403))

        val states = recordStates(harness.contactViewModel().contacts)

        assertThat(states.awaitCount(1)).containsExactly(Result.success(listOf(jordi)))
        assertThat(harness.cacheTimestamp()).isNull()
        assertThat(backend.requests.map { it.path }).containsExactly("/contact/list")
    }

    @Test
    fun givenNotFound_whenRefreshingContacts_thenStoredContactsEmitted() {
        givenStoredJordiAndFailingRefresh(httpError(404))

        val states = recordStates(harness.contactViewModel().contacts)

        assertThat(states.awaitCount(1)).containsExactly(Result.success(listOf(jordi)))
        assertThat(harness.cacheTimestamp()).isNull()
        assertThat(backend.requests.map { it.path }).containsExactly("/contact/list")
    }

    @Test
    fun givenServerError_whenRefreshingContacts_thenStoredContactsEmitted() {
        givenStoredJordiAndFailingRefresh(httpError(500))

        val states = recordStates(harness.contactViewModel().contacts)

        assertThat(states.awaitCount(1)).containsExactly(Result.success(listOf(jordi)))
        assertThat(harness.cacheTimestamp()).isNull()
        assertThat(backend.requests.map { it.path }).containsExactly("/contact/list")
    }

    @Test
    fun givenMalformedJson_whenRefreshingContacts_thenStoredContactsEmitted() {
        givenStoredJordiAndFailingRefresh(malformedJson())

        val states = recordStates(harness.contactViewModel().contacts)

        assertThat(states.awaitCount(1)).containsExactly(Result.success(listOf(jordi)))
        assertThat(harness.cacheTimestamp()).isNull()
        assertThat(backend.requests.map { it.path }).containsExactly("/contact/list")
    }

    @Test
    fun givenNoStoredContacts_whenRefreshFails_thenEmptyListEmitted() {
        harness.givenLoggedInUser()
        harness.givenExpiredCache()
        backend.respondTo("GET", "/contact/list", httpError(500))

        val states = recordStates(harness.contactViewModel().contacts)

        assertThat(states.awaitCount(1)).containsExactly(Result.success(emptyList<Friend>()))
        assertThat(harness.cacheTimestamp()).isNull()
    }

    @Test
    fun givenStoredContactsAndBackendReturnsEmptyList_whenCacheExpired_thenEmptyListEmitted() {
        harness.givenLoggedInUser()
        harness.givenStoredFriends(3, jordi.toEntity(3))
        harness.givenExpiredCache()
        backend.respondTo("GET", "/contact/list", ok("contact/contact_list_empty.json"))

        val states = recordStates(harness.contactViewModel().contacts)

        assertThat(states.awaitCount(1)).containsExactly(Result.success(emptyList<Friend>()))
        assertThat(harness.storedFriends(3)).isEmpty()
    }

    @Test
    fun givenValidCacheOlderThanNow_whenObservingContacts_thenCacheTimestampKept() {
        harness.givenLoggedInUser()
        harness.givenStoredFriends(3, jordi.toEntity(3))
        harness.givenCacheTimestamp(harness.time.now - 1_000)

        val states = recordStates(harness.contactViewModel().contacts)

        states.awaitCount(1)
        assertThat(harness.cacheTimestamp()).isEqualTo(harness.time.now - 1_000)
        assertThat(backend.requests).isEmpty()
    }

    @Test
    fun givenDatabaseClosed_whenObservingContacts_thenFailureEmitted() {
        harness.givenLoggedInUser()
        harness.givenValidCache()
        harness.database.close()

        val states = recordStates(harness.contactViewModel().contacts)

        assertThat(states.awaitCount(1).single().isFailure).isTrue()
        val error = logs.awaitError()
        assertThat(error.message).isEqualTo("Error observing contacts")
        assertThat(error.throwable).isNotNull()
    }

    @Test
    fun givenObservingContacts_whenContactListRefreshedByOtherWriter_thenNewListEmitted() {
        harness.givenLoggedInUser()
        harness.givenStoredFriends(3, jordi.toEntity(3))
        harness.givenValidCache()
        val states = recordStates(harness.contactViewModel().contacts)
        states.awaitCount(1)

        harness.givenStoredFriends(3, marta.toEntity(3))

        assertThat(states.awaitCount(2).last()).isEqualTo(Result.success(listOf(jordi, marta)))
    }

    private fun givenStoredJordiAndFailingRefresh(response: FakeResponse) {
        harness.givenLoggedInUser()
        harness.givenStoredFriends(3, jordi.toEntity(3))
        harness.givenExpiredCache()
        backend.respondTo("GET", "/contact/list", response)
    }
}
