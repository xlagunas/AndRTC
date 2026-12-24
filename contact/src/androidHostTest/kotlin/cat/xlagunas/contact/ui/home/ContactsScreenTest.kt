package cat.xlagunas.contact.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasNoClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import cat.xlagunas.contact.core.jordi
import cat.xlagunas.contact.core.marta
import cat.xlagunas.contact.domain.Friend
import cat.xlagunas.contact.ui.ActionState
import cat.xlagunas.contact.ui.ContactListState
import cat.xlagunas.core.message.AppMessage
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.test.utils.RecordingPictureLoader
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ContactsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val queries = mutableListOf<String>()
    private val accepted = mutableListOf<Friend>()
    private val rejected = mutableListOf<Friend>()
    private val called = mutableListOf<Friend>()
    private val errorsHandled = mutableListOf<Boolean>()
    private val messagesShown = mutableListOf<AppMessage>()
    private var addContactClicks = 0
    private var openProfileClicks = 0

    private fun show(
        listState: ContactListState = ContactListState.Loaded(listOf(marta, jordi, jordina)),
        query: String = "",
        actionState: ActionState<ContactAction> = ActionState.Idle,
        message: AppMessage? = null,
        currentUser: CurrentUser = CurrentUser(displayName = "Anna Puig", username = "anna"),
    ) {
        composeRule.setContent {
            VivTheme {
                ContactsScreen(
                    listState = listState,
                    query = query,
                    currentUser = currentUser,
                    actionState = actionState,
                    onQueryChange = { queries += it },
                    onAccept = { accepted += it },
                    onReject = { rejected += it },
                    onCall = { called += it },
                    onAddContact = { addContactClicks++ },
                    onOpenProfile = { openProfileClicks++ },
                    onErrorHandled = { errorsHandled += it },
                    message = message,
                    onMessageShown = { messagesShown += it },
                )
            }
        }
    }

    @Test
    fun givenPictures_whenShown_thenAskedForTheTopBarTheRequestAndTheContact() {
        val pictures = RecordingPictureLoader(RuntimeEnvironment.getApplication())
        pictures.use {
            show(
                listState =
                    ContactListState.Loaded(
                        listOf(
                            jordi.copy(image = "https://example.com/jordi.png"),
                            jordina.copy(image = "https://example.com/jordina.png"),
                        ),
                    ),
                currentUser = CurrentUser("Anna Puig", "anna", "https://example.com/anna.png"),
            )
            composeRule.waitForIdle()

            assertThat(pictures.requested).containsExactlyInAnyOrder(
                "https://example.com/anna.png",
                "https://example.com/jordi.png",
                "https://example.com/jordina.png",
            )
        }
    }

    @Test
    fun givenPendingRequest_whenShown_thenRequestsSectionWithBadgeCount() {
        show()

        composeRule.onNodeWithTag("requests_section").assertIsDisplayed()
        composeRule.onNodeWithTag("requests_badge", useUnmergedTree = true).assertTextEquals("1")
    }

    @Test
    fun givenNoPendingRequest_whenShown_thenNoRequestsSection() {
        show(listState = ContactListState.Loaded(listOf(jordi)))

        composeRule.onNodeWithTag("requests_section").assertDoesNotExist()
    }

    @Test
    fun givenPendingRequest_whenAcceptClicked_thenOnAccept() {
        show()

        composeRule.onNodeWithTag("accept_friendship_button").performClick()

        assertThat(accepted).containsExactly(marta)
    }

    @Test
    fun givenPendingRequest_whenRejectClicked_thenOnReject() {
        show()

        composeRule.onNodeWithTag("reject_friendship_button").performClick()

        assertThat(rejected).containsExactly(marta)
    }

    @Test
    fun givenContact_whenCallClicked_thenOnCall() {
        show()

        composeRule.onNodeWithTag("call_friend_button").performClick()

        assertThat(called).containsExactly(jordi)
    }

    @Test
    fun givenContact_whenRowShown_thenRowHasNoClickAction() {
        show()

        composeRule
            .onNodeWithTag("contact_row_jordi")
            .assert(hasNoClickAction())
            .assertTextContains("Jordi")
            .assertTextContains("@jordi")
    }

    @Test
    fun givenSentRequest_whenShown_thenWaitingForReplyWithoutCallButton() {
        show()

        composeRule.onNodeWithTag("contact_row_jordina").assertTextContains("Waiting for reply")
        composeRule.onAllNodesWithTag("call_friend_button").assertCountEquals(1)
    }

    @Test
    fun givenNoContacts_whenShown_thenEmptyStateAndButtonOpensSheet() {
        show(listState = ContactListState.Loaded(emptyList()))

        composeRule.onNodeWithText("No contacts yet").assertIsDisplayed()
        composeRule.onNodeWithTag("empty_add_contact_button").performClick()

        assertThat(addContactClicks).isEqualTo(1)
    }

    @Test
    fun givenContacts_whenFabClicked_thenOnAddContact() {
        show()

        composeRule.onNodeWithTag("add_contact_button").performClick()

        assertThat(addContactClicks).isEqualTo(1)
    }

    @Test
    fun givenUser_whenAvatarClicked_thenOnOpenProfile() {
        show()

        composeRule.onNodeWithTag("action_profile").performClick()

        assertThat(openProfileClicks).isEqualTo(1)
    }

    @Test
    fun givenSearchField_whenTyping_thenOnQueryChange() {
        show()

        composeRule.onNodeWithTag("search").performTextInput("mar")

        assertThat(queries.last()).isEqualTo("mar")
    }

    @Test
    fun givenQuery_whenShown_thenOnlyMatchingContacts() {
        show(listState = ContactListState.Loaded(listOf(jordi, pau)), query = "jor")

        composeRule.onNodeWithTag("contact_row_jordi").assertIsDisplayed()
        composeRule.onNodeWithTag("contact_row_pau").assertDoesNotExist()
    }

    @Test
    fun givenQueryWithoutMatches_whenShown_thenNoMatchesTextAndNoEmptyState() {
        show(listState = ContactListState.Loaded(listOf(marta, jordi, pau)), query = "zzz")

        composeRule.onNodeWithTag("contacts_no_matches").assertIsDisplayed()
        composeRule.onNodeWithTag("contacts_empty").assertDoesNotExist()
        composeRule.onNodeWithTag("requests_section").assertIsDisplayed()
    }

    @Test
    fun givenLoading_whenShown_thenProgressAndSearchField() {
        show(listState = ContactListState.Loading)

        composeRule.onNodeWithTag("contacts_loading").assertIsDisplayed()
        composeRule.onNodeWithTag("search").assertIsDisplayed()
    }

    @Test
    fun givenListError_whenShown_thenErrorPlaceholder() {
        show(listState = ContactListState.Error(RuntimeException("boom")))

        composeRule.onNodeWithText("Something went wrong").assertIsDisplayed()
    }

    @Test
    fun givenRefreshFailed_whenTryAgainClicked_thenErrorHandledWithRetry() {
        show(actionState = ActionState.Failed(ContactAction.Refresh, id = 1))

        composeRule.onNodeWithText("Couldn't load your contacts").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()

        assertThat(errorsHandled).containsExactly(true)
    }

    @Test
    fun givenAcceptFailed_whenSnackbarDismissed_thenErrorHandledWithoutRetry() {
        show(actionState = ActionState.Failed(ContactAction.Accept(marta), id = 1))

        composeRule.onNodeWithText("Couldn't accept the request").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Dismiss").performClick()
        composeRule.waitForIdle()

        assertThat(errorsHandled).containsExactly(false)
    }

    @Test
    fun givenRefreshFailed_whenRetryFailsAgainBeforeNextFrame_thenSnackbarShownAgain() {
        var actionState: ActionState<ContactAction> by mutableStateOf(ActionState.Failed(ContactAction.Refresh, id = 1))
        composeRule.setContent {
            VivTheme {
                ContactsScreen(
                    listState = ContactListState.Loaded(listOf(jordi)),
                    query = "",
                    currentUser = CurrentUser(displayName = "Anna Puig", username = "anna"),
                    actionState = actionState,
                    onQueryChange = {},
                    onAccept = {},
                    onReject = {},
                    onCall = {},
                    onAddContact = {},
                    onOpenProfile = {},
                    onErrorHandled = { retry ->
                        errorsHandled += retry
                        // Like the ViewModel: the retry goes back to Idle and fails again before
                        // the next frame, so the screen never sees the intermediate state.
                        actionState = ActionState.Idle
                        actionState = ActionState.Failed(ContactAction.Refresh, id = errorsHandled.size + 1L)
                    },
                    message = null,
                    onMessageShown = {},
                )
            }
        }

        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Couldn't load your contacts").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()
        assertThat(errorsHandled).containsExactly(true, true)
    }

    @Test
    fun givenWelcomeBack_whenShown_thenSnackbarUntilTimeoutThenMessageShown() {
        composeRule.mainClock.autoAdvance = false
        show(message = AppMessage.WelcomeBack("jordi"))
        composeRule.mainClock.advanceTimeBy(500)

        composeRule.onNodeWithText("Welcome back, jordi").assertIsDisplayed()
        assertThat(messagesShown).isEmpty()

        // SnackbarDuration.Short is 4 s.
        composeRule.mainClock.advanceTimeBy(5_000)

        composeRule.onNodeWithText("Welcome back, jordi").assertDoesNotExist()
        assertThat(messagesShown).containsExactly(AppMessage.WelcomeBack("jordi"))
    }

    @Test
    fun givenGoogleLinked_whenShown_thenSaysSo() {
        show(message = AppMessage.GoogleLinked)

        composeRule.onNodeWithText("Google linked to your account").assertIsDisplayed()
    }

    @Test
    fun givenGoogleNotLinked_whenShown_thenSaysSo() {
        show(message = AppMessage.GoogleNotLinked)

        composeRule.onNodeWithText("You are logged in, but Google was not linked").assertIsDisplayed()
    }

    @Test
    fun givenCallsUnavailableMessage_whenShown_thenSnackbarSaysIt() {
        show(message = AppMessage.CallsUnavailable)

        composeRule.onNodeWithText("Calls are not available on iPhone yet").assertIsDisplayed()
    }

    @Test
    fun givenWelcomeBackShowing_whenScreenLeavesComposition_thenMessageShown() {
        composeRule.mainClock.autoAdvance = false
        var visible by mutableStateOf(true)
        composeRule.setContent {
            VivTheme {
                if (visible) {
                    ContactsScreen(
                        listState = ContactListState.Loaded(listOf(jordi)),
                        query = "",
                        currentUser = CurrentUser(displayName = "Anna Puig", username = "anna"),
                        actionState = ActionState.Idle,
                        message = AppMessage.WelcomeBack("jordi"),
                        onQueryChange = {},
                        onAccept = {},
                        onReject = {},
                        onCall = {},
                        onAddContact = {},
                        onOpenProfile = {},
                        onErrorHandled = {},
                        onMessageShown = { messagesShown += it },
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.onNodeWithText("Welcome back, jordi").assertIsDisplayed()

        visible = false
        Snapshot.sendApplyNotifications()
        composeRule.mainClock.advanceTimeBy(500)

        composeRule.onNodeWithTag("add_contact_button").assertDoesNotExist()
        assertThat(messagesShown).containsExactly(AppMessage.WelcomeBack("jordi"))
    }

    @Test
    fun givenWelcomeBackShowing_whenFabClicked_thenOnAddContact() {
        composeRule.mainClock.autoAdvance = false
        show(message = AppMessage.WelcomeBack("jordi"))
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.onNodeWithText("Welcome back, jordi").assertIsDisplayed()

        composeRule.onNodeWithTag("add_contact_button").performClick()

        assertThat(addContactClicks).isEqualTo(1)
    }

    private companion object {
        val jordina = Friend(12, "jordina", "Jordina", "", "jordina@example.com", "REQUESTED")
        val pau = Friend(13, "pau", "Pau", "", "pau@example.com", "ACCEPTED")
    }
}
