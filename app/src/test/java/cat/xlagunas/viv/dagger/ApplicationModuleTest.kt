package cat.xlagunas.viv.dagger

import assertk.assertThat
import assertk.assertions.isSameInstanceAs
import kotlinx.coroutines.Dispatchers
import org.junit.Test

class ApplicationModuleTest {
    @Test
    fun givenApplicationModule_whenProvideCoroutineDispatchers_thenUsesStandardDispatchers() {
        val dispatchers = ApplicationModule().provideCoroutineDispatchers()

        assertThat(dispatchers.io).isSameInstanceAs(Dispatchers.IO)
        assertThat(dispatchers.main).isSameInstanceAs(Dispatchers.Main)
        assertThat(dispatchers.default).isSameInstanceAs(Dispatchers.Default)
    }
}
