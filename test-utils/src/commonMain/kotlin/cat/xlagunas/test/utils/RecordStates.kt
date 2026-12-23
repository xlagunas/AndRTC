package cat.xlagunas.test.utils

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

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
