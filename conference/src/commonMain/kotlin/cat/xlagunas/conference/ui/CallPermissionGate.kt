package cat.xlagunas.conference.ui

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The camera and the microphone, together: a call needs both. */
enum class CallPermissionStatus {
    Granted,

    /** The system can still ask for what is missing. */
    CanAsk,

    /** Only the settings can change it. */
    Denied,
}

interface CallPermissions {
    fun status(): CallPermissionStatus

    /** Asks for what is missing and returns once answered. */
    suspend fun request()

    fun openSettings()
}

/**
 * What stands before a call where the system asks only once (iOS): explains why before asking, points to
 * the settings when it was denied, and calls [onGranted] once, when both are granted. Main thread only.
 */
class CallPermissionGate(
    private val permissions: CallPermissions,
    private val onGranted: () -> Unit,
) {
    private var started = false
    private val _screen = MutableStateFlow<PermissionsScreenMode?>(null)

    /** The page to show over the call, or null when nothing covers it. */
    internal val screen: StateFlow<PermissionsScreenMode?> = _screen.asStateFlow()

    /** When the call opens, and whenever the app comes back to the front: the settings may have changed. */
    fun check() {
        if (started) return
        _screen.value =
            when (permissions.status()) {
                CallPermissionStatus.Granted -> null
                CallPermissionStatus.CanAsk -> PermissionsScreenMode.Explain
                CallPermissionStatus.Denied -> PermissionsScreenMode.Settings
            }
        if (_screen.value == null) {
            started = true
            onGranted()
        }
    }

    /** The button of the page. */
    suspend fun allow() {
        if (_screen.value == PermissionsScreenMode.Settings) {
            permissions.openSettings()
        } else {
            permissions.request()
            check()
        }
    }
}
