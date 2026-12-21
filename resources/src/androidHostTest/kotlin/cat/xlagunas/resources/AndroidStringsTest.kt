package cat.xlagunas.resources

import kotlinx.coroutines.test.runTest
import org.jetbrains.compose.resources.getString
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class AndroidStringsTest : StringsContract() {
    @Test
    @Config(qualifiers = "ca")
    fun givenCatalanDevice_whenGetString_thenCatalanTextIsLoaded() =
        runTest {
            assertEquals("Inicia la sessió", getString(Res.string.login_button))
            assertEquals("Truca a Jordi", getString(Res.string.contacts_call_description, "Jordi"))
        }

    @Test
    @Config(qualifiers = "es")
    fun givenSpanishDevice_whenGetString_thenSpanishTextIsLoaded() =
        runTest {
            assertEquals("Iniciar sesión", getString(Res.string.login_button))
            assertEquals("Llamar a Jordi", getString(Res.string.contacts_call_description, "Jordi"))
        }
}
