package cat.xlagunas.user.profile

import androidx.compose.ui.test.junit4.createComposeRule
import cat.xlagunas.user.User
import cat.xlagunas.user.captureVivScreenshot
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h900dp")
class ProfileScreenScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun capture(
        name: String,
        darkTheme: Boolean,
        userState: ProfileUserState = ProfileUserState.Loaded(User(3, "anna", "Anna", "Puig", "anna@example.com", "", null)),
        logoutState: LogoutState = LogoutState.Idle,
        notificationsOff: Boolean = false,
        linkState: LinkState = LinkState.Idle,
    ) = composeRule.captureVivScreenshot(name = name, darkTheme = darkTheme) {
        ProfileScreen(
            userState = userState,
            logoutState = logoutState,
            notificationsOff = notificationsOff,
            onBack = {},
            onLogout = {},
            onOpenNotificationSettings = {},
            linkState = linkState,
            onLinkGoogle = {},
        )
    }

    @Test
    fun givenLightTheme_whenProfileLoaded_thenMatchesBaseline() = capture("profile_loaded", darkTheme = false)

    @Test
    fun givenDarkTheme_whenProfileLoaded_thenMatchesBaseline() = capture("profile_loaded", darkTheme = true)

    @Test
    fun givenLightTheme_whenNotificationsOff_thenMatchesBaseline() =
        capture("profile_notifications_off", darkTheme = false, notificationsOff = true)

    @Test
    fun givenDarkTheme_whenNotificationsOff_thenMatchesBaseline() =
        capture("profile_notifications_off", darkTheme = true, notificationsOff = true)

    @Test
    fun givenLightTheme_whenLoggingOut_thenMatchesBaseline() =
        capture("profile_logging_out", darkTheme = false, logoutState = LogoutState.InProgress)

    @Test
    fun givenDarkTheme_whenLoggingOut_thenMatchesBaseline() =
        capture("profile_logging_out", darkTheme = true, logoutState = LogoutState.InProgress)
}
