package cat.xlagunas.contact.ui.add

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import cat.xlagunas.contact.domain.Friend
import cat.xlagunas.contact.ui.ActionState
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
class AddContactSheetTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val added = mutableListOf<Friend>()
    private val errorsHandled = mutableListOf<Boolean>()
    private var searches = 0

    private fun show(
        query: String = "a",
        searchState: AddContactSearchState = AddContactSearchState.Results(results),
        actionState: ActionState<AddContactAction> = ActionState.Idle,
    ) {
        composeRule.setContent {
            VivTheme {
                AddContactSheet(
                    query = query,
                    searchState = searchState,
                    actionState = actionState,
                    onQueryChange = {},
                    onSearch = { searches++ },
                    onAdd = { added += it },
                    onErrorHandled = { errorsHandled += it },
                    onDismiss = {},
                )
            }
        }
    }

    @Test
    fun givenResultWithPicture_whenShown_thenAsksForIt() {
        RecordingPictureLoader(RuntimeEnvironment.getApplication()).use { pictures ->
            val withPicture = ana.copy(image = "https://example.com/ana.png")

            show(searchState = AddContactSearchState.Results(listOf(SearchResult(withPicture, SearchResultStatus.Add))))
            composeRule.waitForIdle()

            assertThat(pictures.requested).containsExactly("https://example.com/ana.png")
        }
    }

    @Test
    fun givenResults_whenShown_thenEachStatusRendered() {
        show()

        composeRule.onNode(inRow("a", hasTestTag("add_friend_button"))).assertIsEnabled()
        composeRule.onNode(inRow("b", hasTestTag("request_sent_label"))).assertIsNotEnabled()
        // The label is plain text merged into its row, so it is matched in the unmerged tree.
        composeRule
            .onNode(inRow("c", hasTestTag("already_contact_label") and hasText("Already a contact")), useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun givenAddResult_whenAddClicked_thenOnAdd() {
        show()

        composeRule.onNodeWithTag("add_friend_button").performClick()

        assertThat(added).containsExactly(ana)
    }

    @Test
    fun givenAddInProgress_whenShown_thenAddButtonDisabled() {
        show(actionState = ActionState.InProgress(AddContactAction.Add(ana)))

        composeRule.onNodeWithTag("add_friend_button").assertIsNotEnabled()
    }

    @Test
    fun givenQuery_whenImeSearch_thenOnSearch() {
        show(query = "jor", searchState = AddContactSearchState.Idle)

        composeRule.onNodeWithTag("add_contact_search").performImeAction()

        assertThat(searches).isEqualTo(1)
    }

    @Test
    fun givenEmptyResults_whenShown_thenNoPeopleFound() {
        show(searchState = AddContactSearchState.Results(emptyList()))

        composeRule.onNodeWithTag("add_contact_no_results").assertIsDisplayed()
        composeRule.onNodeWithText("No people found").assertIsDisplayed()
    }

    @Test
    fun givenAddFailed_whenTryAgainClicked_thenErrorHandledWithRetry() {
        show(actionState = ActionState.Failed(AddContactAction.Add(ana), id = 1))

        composeRule.onNodeWithText("Couldn't send the request").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()

        assertThat(errorsHandled).containsExactly(true)
    }

    @Test
    fun givenSearchFailed_whenRetryFailsAgainBeforeNextFrame_thenSnackbarShownAgain() {
        var actionState: ActionState<AddContactAction> by mutableStateOf(ActionState.Failed(AddContactAction.Search("a"), id = 1))
        composeRule.setContent {
            VivTheme {
                AddContactSheet(
                    query = "a",
                    searchState = AddContactSearchState.Idle,
                    actionState = actionState,
                    onQueryChange = {},
                    onSearch = {},
                    onAdd = {},
                    onErrorHandled = { retry ->
                        errorsHandled += retry
                        // Like the ViewModel: a search retry sets no InProgress state, goes back to
                        // Idle and fails again before the next frame.
                        actionState = ActionState.Idle
                        actionState = ActionState.Failed(AddContactAction.Search("a"), id = errorsHandled.size + 1L)
                    },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Couldn't search right now").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()
        assertThat(errorsHandled).containsExactly(true, true)
    }

    private fun inRow(
        username: String,
        matcher: SemanticsMatcher,
    ) = matcher and hasAnyAncestor(hasTestTag("add_result_$username"))

    private companion object {
        val ana = Friend(1, "a", "Ana", "", "a@example.com", "NONE")
        val bru = Friend(2, "b", "Bru", "", "b@example.com", "REQUESTED")
        val cesc = Friend(3, "c", "Cesc", "", "c@example.com", "ACCEPTED")
        val results =
            listOf(
                SearchResult(ana, SearchResultStatus.Add),
                SearchResult(bru, SearchResultStatus.Sent),
                SearchResult(cesc, SearchResultStatus.AlreadyContact),
            )
    }
}
