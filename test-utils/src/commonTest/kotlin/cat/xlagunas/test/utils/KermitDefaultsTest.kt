package cat.xlagunas.test.utils

import assertk.assertThat
import assertk.assertions.isTrue
import co.touchlab.kermit.Logger
import kotlin.test.Test

class KermitDefaultsTest {
    @Test
    fun givenDefaultKermitConfig_whenLogging_thenDoesNotThrow() {
        val result =
            runCatching {
                Logger.d("x")
                Logger.e("y", RuntimeException())
            }

        assertThat(result.isSuccess).isTrue()
    }
}
