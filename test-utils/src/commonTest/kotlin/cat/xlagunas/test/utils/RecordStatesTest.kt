package cat.xlagunas.test.utils

import assertk.assertThat
import assertk.assertions.containsExactly
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecordStatesTest {
    @Test
    fun givenFlow_whenEmitting_thenRecorded() =
        runTest {
            val flow = MutableSharedFlow<Int>()
            val recorder = recordStates(flow, backgroundScope)

            flow.emit(1)
            flow.emit(2)

            assertThat(recorder.values).containsExactly(1, 2)
        }

    @Test
    fun givenFlowRecorder_whenClosed_thenStopsRecording() =
        runTest {
            val flow = MutableStateFlow(1)
            val recorder = recordStates(flow, backgroundScope)

            recorder.close()
            flow.value = 2
            runCurrent()

            assertThat(recorder.values).containsExactly(1)
        }
}
