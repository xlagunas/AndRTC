package cat.xlagunas.test.utils

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import assertk.assertions.messageContains
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.time.Duration.Companion.milliseconds

class StateRecorderTest {
    private fun inBackground(block: () -> Unit) {
        CoroutineScope(Dispatchers.Default).launch { block() }
    }

    @Test
    fun givenRecordedValues_whenAwaitCount_thenReturnsThemInOrder() {
        val recorder = StateRecorder<Int>()
        recorder.record(1)
        recorder.record(2)

        assertThat(recorder.awaitCount(2)).containsExactly(1, 2)
    }

    @Test
    fun givenValuesFromAnotherThread_whenAwaitCount_thenReturnsOnceAvailable() {
        val recorder = StateRecorder<Int>()

        inBackground { listOf(1, 2, 3).forEach(recorder::record) }

        assertThat(recorder.awaitCount(3)).containsExactly(1, 2, 3)
    }

    @Test
    fun givenTooFewValues_whenAwaitCount_thenFailsListingRecordedValues() {
        val recorder = StateRecorder<String>()
        recorder.record("a")

        assertFailure { recorder.awaitCount(2, 100.milliseconds) }
            .isInstanceOf(AssertionError::class)
            .messageContains("[a]")
    }

    @Test
    fun givenMatchingValue_whenAwaitValue_thenReturnsIt() {
        val recorder = StateRecorder<Int>()

        inBackground { listOf(1, 2, 3).forEach(recorder::record) }

        assertThat(recorder.awaitValue { it > 1 }).isEqualTo(2)
    }

    @Test
    fun givenNullRecorded_whenAwaitValueMatchingNull_thenReturnsNull() {
        val recorder = StateRecorder<String?>()
        recorder.record(null)

        assertThat(recorder.awaitValue(100.milliseconds) { it == null }).isNull()
    }

    @Test
    fun givenNoMatchingValue_whenAwaitValue_thenFailsListingRecordedValues() {
        val recorder = StateRecorder<String?>()
        recorder.record("a")

        assertFailure { recorder.awaitValue(100.milliseconds) { it == null } }
            .isInstanceOf(AssertionError::class)
            .messageContains("[a]")
    }

    @Test
    fun givenRecorder_whenClosedTwice_thenOnCloseRunsOnce() {
        var closed = 0
        val recorder = StateRecorder<Int> { closed++ }

        recorder.close()
        recorder.close()

        assertThat(closed).isEqualTo(1)
    }

    @Test
    fun givenConcurrentRecords_whenReading_thenNoValueLost() {
        val recorder = StateRecorder<Int>()

        repeat(4) { inBackground { repeat(1000) { recorder.record(it) } } }
        recorder.awaitCount(1)
        // Bounded: reading in a tight loop until the writers finish starves them of the lock on iOS.
        val sizes = List(1000) { recorder.values.size }

        assertThat(sizes).isEqualTo(sizes.sorted())
        assertThat(recorder.awaitCount(4000)).hasSize(4000)
    }
}
