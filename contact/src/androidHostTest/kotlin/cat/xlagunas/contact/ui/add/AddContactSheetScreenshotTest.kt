package cat.xlagunas.contact.ui.add

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import cat.xlagunas.contact.domain.Friend
import cat.xlagunas.contact.ui.ActionState
import cat.xlagunas.contact.vivRoborazziOptions
import cat.xlagunas.designsystem.theme.VivTheme
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h900dp")
class AddContactSheetScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun givenLightSystemTheme_whenResults_thenMatchesBaseline() {
        composeRule.setContent { SheetContent() }
        composeRule.waitForIdle()
        captureScreenRoboImage("src/androidHostTest/screenshots/add_contact_sheet_light.png", roborazziOptions = vivRoborazziOptions)
    }

    @Test
    @Config(qualifiers = "+night")
    fun givenDarkSystemTheme_whenResults_thenMatchesBaseline() {
        composeRule.setContent { SheetContent() }
        composeRule.waitForIdle()
        captureScreenRoboImage("src/androidHostTest/screenshots/add_contact_sheet_dark.png", roborazziOptions = vivRoborazziOptions)
    }
}

@Composable
private fun SheetContent() {
    VivTheme {
        Surface(Modifier.fillMaxSize()) {
            AddContactSheet(
                query = "jor",
                searchState =
                    AddContactSearchState.Results(
                        listOf(
                            SearchResult(Friend(20, "jordi.v", "Jordi Vila", "", "jv@example.com", "NONE"), SearchResultStatus.Add),
                            SearchResult(Friend(12, "jordina", "Jordina", "", "jordina@example.com", "REQUESTED"), SearchResultStatus.Sent),
                            SearchResult(
                                Friend(10, "jordi", "Jordi", "", "jordi@example.com", "ACCEPTED"),
                                SearchResultStatus.AlreadyContact,
                            ),
                        ),
                    ),
                actionState = ActionState.Idle,
                onQueryChange = {},
                onSearch = {},
                onAdd = {},
                onErrorHandled = {},
                onDismiss = {},
            )
        }
    }
}
