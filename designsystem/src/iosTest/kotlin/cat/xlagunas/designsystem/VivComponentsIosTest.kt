package cat.xlagunas.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import assertk.assertThat
import assertk.assertions.isEqualTo
import cat.xlagunas.designsystem.components.VivPrimaryButton
import cat.xlagunas.designsystem.platform.VivAddContactEntry
import cat.xlagunas.designsystem.platform.VivListRow
import cat.xlagunas.designsystem.platform.VivTopBar
import cat.xlagunas.designsystem.theme.VivTheme
import kotlin.test.Test

/** Renders the design system on iOS; its look is covered by the Android screenshots. */
@OptIn(ExperimentalTestApi::class)
class VivComponentsIosTest {
    @Test
    fun givenVivComponents_whenRenderedOnIos_thenShownAndClickable() =
        runComposeUiTest {
            var clicks = 0
            setContent {
                VivTheme {
                    Column {
                        VivTopBar(title = "Contacts")
                        VivListRow(headline = "Ada Lovelace", supporting = "ada")
                        VivPrimaryButton(text = "Call", onClick = { clicks++ })
                        VivAddContactEntry(text = "Add contact", onClick = {})
                    }
                }
            }

            onNodeWithText("Contacts").assertIsDisplayed()
            onNodeWithText("Ada Lovelace").assertIsDisplayed()
            onNodeWithText("Add contact").assertIsDisplayed()
            onNodeWithText("Call").performClick()
            waitForIdle()
            assertThat(clicks).isEqualTo(1)
        }
}
