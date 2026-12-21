package cat.xlagunas.resources

import kotlinx.coroutines.test.runTest
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals

/** What every platform must be able to do with the shared strings. Each platform runs it as a subclass. */
abstract class StringsContract {
    @Test
    fun givenEachFeature_whenGetString_thenEnglishTextIsLoaded() =
        runTest {
            assertEquals("Log in", getString(Res.string.login_button))
            assertEquals("Add contact", getString(Res.string.contacts_add_contact))
            assertEquals("Incoming video call", getString(Res.string.notification_incoming_call))
            assertEquals("Couldn't start the call", getString(Res.string.call_failed))
        }

    @Test
    fun givenStringWithArgument_whenGetString_thenArgumentIsReplaced() =
        runTest {
            assertEquals("No contacts match \"zzz\"", getString(Res.string.contacts_no_matches, "zzz"))
            assertEquals("anna successfully registered, please log in", getString(Res.string.registration_successful, "anna"))
            assertEquals("@anna", getString(Res.string.profile_username, "anna"))
        }
}
