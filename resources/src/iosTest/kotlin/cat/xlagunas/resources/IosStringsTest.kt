package cat.xlagunas.resources

import kotlinx.coroutines.test.runTest
import org.jetbrains.compose.resources.getString
import platform.Foundation.NSUserDefaults
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class IosStringsTest : StringsContract() {
    @AfterTest
    fun restoreLanguage() = NSUserDefaults.standardUserDefaults.removeObjectForKey(LANGUAGES)

    @Test
    fun givenCatalanDevice_whenGetString_thenCatalanTextIsLoaded() =
        runTest {
            useLanguage("ca")
            assertEquals("Inicia la sessió", getString(Res.string.login_button))
            assertEquals("Truca a Jordi", getString(Res.string.contacts_call_description, "Jordi"))
        }

    @Test
    fun givenSpanishDevice_whenGetString_thenSpanishTextIsLoaded() =
        runTest {
            useLanguage("es")
            assertEquals("Iniciar sesión", getString(Res.string.login_button))
            assertEquals("Llamar a Jordi", getString(Res.string.contacts_call_description, "Jordi"))
        }

    private fun useLanguage(language: String) = NSUserDefaults.standardUserDefaults.setObject(listOf(language), LANGUAGES)

    private companion object {
        const val LANGUAGES = "AppleLanguages"
    }
}
