package cat.xlagunas.core.message

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Holds the [AppMessage] that must survive a navigation until the destination screen shows it.
 * A newer [post] replaces a message that was not shown yet.
 */
@Singleton
class AppMessages
    @Inject
    constructor() {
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
