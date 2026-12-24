package cat.xlagunas.contact

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import assertk.assertThat
import assertk.assertions.containsExactly
import cat.xlagunas.contact.core.jordi
import cat.xlagunas.contact.core.marta
import cat.xlagunas.contact.domain.Friend
import cat.xlagunas.contact.ui.ActionState
import cat.xlagunas.contact.ui.ContactListState
import cat.xlagunas.contact.ui.home.ContactsScreen
import cat.xlagunas.contact.ui.home.CurrentUser
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.resources.Res
import cat.xlagunas.resources.contacts_add_contact
import org.jetbrains.compose.resources.getString
import kotlin.test.Test

/** Renders the contacts home on iOS; its look is covered by the Android screenshots. */
@OptIn(ExperimentalTestApi::class)
class ContactsScreenIosTest {
    @Test
    fun givenRequestAndContact_whenAcceptedAndCalled_thenEachActionGetsItsFriend() =
        runComposeUiTest {
            val accepted = mutableListOf<Friend>()
            val called = mutableListOf<Friend>()
            setContent {
                VivTheme {
                    ContactsScreen(
                        listState = ContactListState.Loaded(listOf(marta, jordi)),
                        query = "",
                        currentUser = CurrentUser(displayName = "Anna Puig", username = "anna"),
                        actionState = ActionState.Idle,
                        message = null,
                        onQueryChange = {},
                        onAccept = { accepted += it },
                        onReject = {},
                        onCall = { called += it },
                        onAddContact = {},
                        onOpenProfile = {},
                        onErrorHandled = {},
                        onMessageShown = {},
                    )
                }
            }

            onNodeWithText(getString(Res.string.contacts_add_contact)).assertIsDisplayed()
            onNodeWithTag("accept_friendship_button").performClick()
            onNodeWithTag("call_friend_button").performClick()
            waitForIdle()

            assertThat(accepted).containsExactly(marta)
            assertThat(called).containsExactly(jordi)
        }
}
