package cat.xlagunas.contact.core

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import cat.xlagunas.contact.ui.ContactListState
import cat.xlagunas.contact.ui.home.CurrentUser
import cat.xlagunas.core.message.AppMessage
import cat.xlagunas.core.persistence.db.UserEntity
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.LogRecorder
import cat.xlagunas.test.utils.NavigationCall
import cat.xlagunas.test.utils.http.FakeBackend
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class ContactHomeCoreTest {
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
    fun givenWelcomeBackPosted_whenObservingMessage_thenMessageExposed() =
        runTest {
            harness.appMessages.post(AppMessage.WelcomeBack("anna"))

            harness.contactViewModel().message.test {
                assertThat(awaitItem()).isEqualTo(AppMessage.WelcomeBack("anna"))
            }
        }

    @Test
    fun givenWelcomeBackShown_whenMessageShown_thenNoMessage() =
        runTest {
            harness.appMessages.post(AppMessage.WelcomeBack("anna"))
            val viewModel = harness.contactViewModel()

            viewModel.message.test {
                assertThat(awaitItem()).isEqualTo(AppMessage.WelcomeBack("anna"))

                viewModel.onMessageShown(AppMessage.WelcomeBack("anna"))

                assertThat(awaitItem()).isNull()
            }
            assertThat(harness.appMessages.pending.value).isNull()
        }

    @Test
    fun givenLoggedInUser_whenObservingCurrentUser_thenNameAndUsername() =
        runTest {
            harness.givenLoggedInUser()

            harness.contactViewModel().currentUser.test {
                assertThat(expectMostRecentItem()).isEqualTo(CurrentUser("Anna Puig", "anna"))
            }
        }

    @Test
    fun givenUserWithoutName_whenObservingCurrentUser_thenUsernameAsName() =
        runTest {
            harness.userDao.insert(UserEntity(3, "anna", "", "", "anna@example.com", null))

            harness.contactViewModel().currentUser.test {
                assertThat(expectMostRecentItem()).isEqualTo(CurrentUser("anna", "anna"))
            }
        }

    @Test
    fun givenUserRowRemoved_whenObservingCurrentUser_thenNull() =
        runTest {
            harness.givenLoggedInUser()

            harness.contactViewModel().currentUser.test {
                assertThat(expectMostRecentItem()).isEqualTo(CurrentUser("Anna Puig", "anna"))

                harness.userDao.deleteData()

                assertThat(awaitItem()).isNull()
            }
        }

    @Test
    fun givenDatabaseClosed_whenObservingCurrentUser_thenNullAndErrorLogged() =
        runTest {
            harness.givenLoggedInUser()
            harness.driver.close()

            harness.contactViewModel().currentUser.test {
                assertThat(expectMostRecentItem()).isNull()
            }
            assertThat(logs.awaitError().message).isEqualTo("Error observing the current user")
        }

    @Test
    fun givenHome_whenOpenProfile_thenProfileShown() {
        harness.givenLoggedInUser()

        harness.contactViewModel().openProfile()

        assertThat(harness.navigator.calls.awaitCount(1)).containsExactly(NavigationCall.ToProfile)
    }

    @Test
    fun givenQueryChanged_whenObserved_thenQueryUpdatedWithoutRequest() =
        runTest {
            harness.givenLoggedInUser()
            harness.givenStoredFriends(3, jordi.toEntity(3))
            harness.givenValidCache()
            val viewModel = harness.contactViewModel()

            viewModel.contactList.test {
                assertThat(expectMostRecentItem()).isEqualTo(ContactListState.Loaded(listOf(jordi)))

                viewModel.onQueryChange("mar")

                assertThat(viewModel.query.value).isEqualTo("mar")
                // Filtering is the screen's job: the list keeps every stored friend.
                assertThat(viewModel.contactList.value).isEqualTo(ContactListState.Loaded(listOf(jordi)))
                expectNoEvents()
            }
            backend.awaitIdle()
            assertThat(backend.requests).isEmpty()
        }
}
