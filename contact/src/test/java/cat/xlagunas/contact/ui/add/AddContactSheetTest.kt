package cat.xlagunas.contact.ui.add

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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
        show(actionState = ActionState.Failed(AddContactAction.Add(ana)))

        composeRule.onNodeWithText("Couldn't send the request").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()

        assertThat(errorsHandled).containsExactly(true)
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
