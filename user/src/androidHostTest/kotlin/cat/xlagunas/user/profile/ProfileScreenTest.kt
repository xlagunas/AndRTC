package cat.xlagunas.user.profile

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.test.utils.RecordingPictureLoader
import cat.xlagunas.user.User
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProfileScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var backClicks = 0
    private var logoutClicks = 0
    private var settingsClicks = 0
    private var linkClicks = 0

    private fun show(
        userState: ProfileUserState = ProfileUserState.Loaded(anna),
        logoutState: LogoutState = LogoutState.Idle,
        notificationsOff: Boolean = false,
        linkState: LinkState = LinkState.Idle,
        onLinkGoogle: (() -> Unit)? = { linkClicks++ },
    ) {
        composeRule.setContent {
            VivTheme {
                ProfileScreen(
                    userState = userState,
                    logoutState = logoutState,
                    notificationsOff = notificationsOff,
                    onBack = { backClicks++ },
                    onLogout = { logoutClicks++ },
                    onOpenNotificationSettings = { settingsClicks++ },
                    linkState = linkState,
                    onLinkGoogle = onLinkGoogle,
                )
            }
        }
    }

    @Test
    fun givenNotificationsOff_whenRowTapped_thenOpensNotificationSettings() {
        show(notificationsOff = true)

        composeRule.onNodeWithTag("profile_notifications_off").performClick()

        assertThat(settingsClicks).isEqualTo(1)
    }

    @Test
    fun givenNotificationsOn_whenShown_thenNoNotificationsRow() {
        show()

        composeRule.onNodeWithTag("profile_notifications_off").assertDoesNotExist()
    }

    @Test
    fun givenNoGoogle_whenShown_thenLinkButtonIsAbsent() {
        show(onLinkGoogle = null)

        composeRule.onNodeWithTag("profile_name").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_link_google").assertDoesNotExist()
    }

    @Test
    fun givenLoadedUser_whenShown_thenShowsNameUsernameAndDetails() {
        show()

        composeRule.onNodeWithTag("profile_name").assertTextContains("Anna Puig")
        composeRule.onNodeWithTag("profile_username").assertTextContains("@anna")
        composeRule.onNodeWithTag("profile_first_name").assertTextContains("Anna", substring = true)
        composeRule.onNodeWithTag("profile_last_name").assertTextContains("Puig", substring = true)
        composeRule.onNodeWithTag("profile_email").assertTextContains("anna@example.com", substring = true)
    }

    @Test
    fun givenUserWithPicture_whenShown_thenAsksForIt() {
        RecordingPictureLoader(RuntimeEnvironment.getApplication()).use { pictures ->
            show(userState = ProfileUserState.Loaded(anna.copy(imageUrl = "https://example.com/anna.png")))
            composeRule.waitForIdle()

            assertThat(pictures.requested).containsExactly("https://example.com/anna.png")
        }
    }

    @Test
    fun givenUserWithoutName_whenShown_thenNameFallsBackToUsername() {
        show(userState = ProfileUserState.Loaded(anna.copy(firstName = "", lastName = "")))

        composeRule.onNodeWithTag("profile_name").assertTextContains("anna")
    }

    @Test
    fun givenLoading_whenShown_thenNoDetailsButLogOutAvailable() {
        show(userState = ProfileUserState.Loading)

        composeRule.onNodeWithTag("profile_name").assertDoesNotExist()
        composeRule.onNodeWithTag("logout_button").assertIsDisplayed().assertIsEnabled()
    }

    @Test
    fun givenIdle_whenLogOutClicked_thenCallsOnLogout() {
        show()

        composeRule.onNodeWithTag("logout_button").performClick()

        assertThat(logoutClicks).isEqualTo(1)
    }

    @Test
    fun givenLogoutInProgress_whenShown_thenLogOutDisabled() {
        show(logoutState = LogoutState.InProgress)

        composeRule.onNodeWithTag("logout_button").assertIsNotEnabled()
    }

    @Test
    fun givenShown_whenBackClicked_thenCallsOnBack() {
        show()

        composeRule.onNodeWithTag("profile_back").performClick()

        assertThat(backClicks).isEqualTo(1)
    }

    @Test
    fun givenLoadedUser_whenLinkGoogleClicked_thenCallsOnLinkGoogle() {
        show()

        composeRule.onNodeWithTag("profile_link_google").performScrollTo().assertTextContains("Link Google account")
        composeRule.onNodeWithTag("profile_link_google").performClick()

        assertThat(linkClicks).isEqualTo(1)
    }

    @Test
    fun givenLinked_whenShown_thenButtonStaysAvailable() {
        show(linkState = LinkState.Linked)

        composeRule.onNodeWithTag("profile_link_google").assertIsEnabled()
    }

    @Test
    fun givenLinking_whenShown_thenLinkButtonDisabled() {
        show(linkState = LinkState.Working)

        composeRule.onNodeWithTag("profile_link_google").assertIsNotEnabled()
    }

    @Test
    fun givenPickerOpen_whenShown_thenLinkButtonDisabled() {
        show(linkState = LinkState.RequestingCredential("nonce"))

        composeRule.onNodeWithTag("profile_link_google").assertIsNotEnabled()
    }

    @Test
    fun givenLogoutInProgress_whenShown_thenLinkButtonDisabled() {
        show(logoutState = LogoutState.InProgress)

        composeRule.onNodeWithTag("profile_link_google").assertIsNotEnabled()
    }

    private companion object {
        val anna = User(3, "anna", "Anna", "Puig", "anna@example.com", "", null)
    }
}
