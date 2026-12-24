package cat.xlagunas.contact.ui.home

import androidx.compose.ui.test.junit4.createComposeRule
import cat.xlagunas.contact.captureVivScreenshot
import cat.xlagunas.contact.core.jordi
import cat.xlagunas.contact.core.marta
import cat.xlagunas.contact.domain.Friend
import cat.xlagunas.contact.ui.ActionState
import cat.xlagunas.contact.ui.ContactListState
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h900dp")
class ContactsScreenScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun capture(
        name: String,
        darkTheme: Boolean,
        listState: ContactListState,
        actionState: ActionState<ContactAction> = ActionState.Idle,
    ) = composeRule.captureVivScreenshot(name = name, darkTheme = darkTheme) {
        ContactsScreen(
            listState = listState,
            query = "",
            currentUser = CurrentUser(displayName = "Anna Puig", username = "anna"),
            actionState = actionState,
            message = null,
            onQueryChange = {},
            onAccept = {},
            onReject = {},
            onCall = {},
            onAddContact = {},
            onOpenProfile = {},
            onErrorHandled = {},
            onMessageShown = {},
        )
    }

    @Test
    fun givenLightTheme_whenLoading_thenMatchesBaseline() =
        capture("contacts_loading", darkTheme = false, listState = ContactListState.Loading)

    @Test
    fun givenDarkTheme_whenLoading_thenMatchesBaseline() =
        capture("contacts_loading", darkTheme = true, listState = ContactListState.Loading)

    @Test
    fun givenLightTheme_whenContent_thenMatchesBaseline() =
        capture("contacts_content", darkTheme = false, listState = ContactListState.Loaded(friends))

    @Test
    fun givenDarkTheme_whenContent_thenMatchesBaseline() =
        capture("contacts_content", darkTheme = true, listState = ContactListState.Loaded(friends))

    @Test
    fun givenLightTheme_whenEmpty_thenMatchesBaseline() =
        capture("contacts_empty", darkTheme = false, listState = ContactListState.Loaded(emptyList()))

    @Test
    fun givenDarkTheme_whenEmpty_thenMatchesBaseline() =
        capture("contacts_empty", darkTheme = true, listState = ContactListState.Loaded(emptyList()))

    @Test
    fun givenLightTheme_whenRefreshFailed_thenMatchesBaseline() =
        capture(
            "contacts_error",
            darkTheme = false,
            listState = ContactListState.Loaded(emptyList()),
            actionState = ActionState.Failed(ContactAction.Refresh, id = 1),
        )

    @Test
    fun givenDarkTheme_whenRefreshFailed_thenMatchesBaseline() =
        capture(
            "contacts_error",
            darkTheme = true,
            listState = ContactListState.Loaded(emptyList()),
            actionState = ActionState.Failed(ContactAction.Refresh, id = 1),
        )

    private companion object {
        val jordina = Friend(12, "jordina", "Jordina", "", "jordina@example.com", "REQUESTED")
        val friends = listOf(marta, jordi, jordina)
    }
}
