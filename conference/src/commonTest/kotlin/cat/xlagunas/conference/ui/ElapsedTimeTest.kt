package cat.xlagunas.conference.ui

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class ElapsedTimeTest {
    @Test
    fun givenZero_whenFormatted_thenMinutesAndSecondsAreZero() {
        assertThat(formatElapsed(Duration.ZERO)).isEqualTo("00:00")
    }

    @Test
    fun givenOneMinuteFiveSeconds_whenFormatted_thenPadsBothFields() {
        assertThat(formatElapsed(1.minutes + 5.seconds)).isEqualTo("01:05")
    }

    @Test
    fun givenJustUnderAnHour_whenFormatted_thenHasNoHours() {
        assertThat(formatElapsed(59.minutes + 59.seconds)).isEqualTo("59:59")
    }

    @Test
    fun givenOneHour_whenFormatted_thenShowsHours() {
        assertThat(formatElapsed(1.hours)).isEqualTo("1:00:00")
    }
}
