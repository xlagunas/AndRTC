package cat.xlagunas.contact.data

import assertk.assertThat
import assertk.assertions.isBetween
import kotlin.test.Test
import kotlin.time.Clock

class SystemTimeProviderTest {
    @Test
    fun givenSystemClock_whenGetTimeMillis_thenReturnsCurrentEpochMillis() {
        val before = Clock.System.now().toEpochMilliseconds()
        val actual = SystemTimeProvider().getTimeMillis()
        val after = Clock.System.now().toEpochMilliseconds()

        assertThat(actual).isBetween(before, after)
    }
}
