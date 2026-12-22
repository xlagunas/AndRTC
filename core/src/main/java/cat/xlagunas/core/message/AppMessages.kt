package cat.xlagunas.core.message

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Holds the [AppMessage] that must survive a navigation until the destination screen shows it.
 * A newer [post] replaces a message that was not shown yet.
 */
@SingleIn(AppScope::class)
@Inject
class AppMessages {
    private val _pending = MutableStateFlow<AppMessage?>(null)
    val pending: StateFlow<AppMessage?> = _pending.asStateFlow()

    fun post(message: AppMessage) {
        _pending.value = message
    }

    /** Clears [message] once shown; a newer message posted meanwhile stays pending. */
    fun consume(message: AppMessage) {
        _pending.compareAndSet(message, null)
    }
}
