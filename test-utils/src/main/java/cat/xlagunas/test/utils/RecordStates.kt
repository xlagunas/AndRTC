package cat.xlagunas.test.utils

import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Records every value the LiveData emits until the recorder is
 * closed. Needs CoreTestRule or InstantTaskExecutorRule.
 */
fun <T> recordStates(source: LiveData<T>): StateRecorder<T> {
    var observer: Observer<T>? = null
    val recorder = StateRecorder<T> { observer?.let(source::removeObserver) }
    observer = Observer<T> { recorder.record(it) }
    source.observeForever(observer)
    return recorder
}

/**
 * Records every value the Flow emits while [scope] is active and the recorder is not closed.
 */
fun <T> recordStates(
    source: Flow<T>,
    scope: CoroutineScope,
): StateRecorder<T> {
    var job: Job? = null
    val recorder = StateRecorder<T> { job?.cancel() }
    job =
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            source.collect { recorder.record(it) }
        }
    return recorder
}
