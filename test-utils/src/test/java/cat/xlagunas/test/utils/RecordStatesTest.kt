package cat.xlagunas.test.utils

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.MutableLiveData
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

class RecordStatesTest {
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    @Test
    fun givenLiveData_whenPostingValues_thenRecorded() {
        val liveData = MutableLiveData<String>()
        val recorder = recordStates(liveData)

        liveData.postValue("x")
        liveData.postValue("y")

        assertThat(recorder.values).containsExactly("x", "y")
    }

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
    fun givenLiveDataRecorder_whenClosed_thenObserverRemoved() {
        val liveData = MutableLiveData<String>()
        val recorder = recordStates(liveData)
        assertThat(liveData.hasObservers()).isTrue()

        recorder.close()

        assertThat(liveData.hasObservers()).isFalse()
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
