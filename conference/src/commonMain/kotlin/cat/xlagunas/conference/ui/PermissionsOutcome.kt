package cat.xlagunas.conference.ui

import cat.xlagunas.conference.domain.MediaRequest

/** Every call starts with the camera and the microphone. */
internal val CALL_MEDIA = MediaRequest(audio = true, video = true)

/** What the conference screen does with a runtime permissions result. */
internal sealed interface PermissionsOutcome {
    /** Every requested permission is granted: start the conference. */
    data object Start : PermissionsOutcome

    /** Denied (or cancelled), and the system can still ask: offer a retry. */
    data object ShowRetry : PermissionsOutcome

    /** Denied and the system won't ask again: send the user to the app settings. */
    data object ShowSettings : PermissionsOutcome

    /** No request is waiting for this result (for example after a recreation): do nothing. */
    data object Ignore : PermissionsOutcome
}

/**
 * Decides what to do with [result] for the [requested] permissions. A requested permission
 * missing from [result] counts as denied. An empty [result] means the request was cancelled
 * or interrupted. [shouldShowRationale] is only asked about denied permissions.
 */
internal fun permissionsOutcome(
    requested: Array<String>,
    result: Map<String, Boolean>,
    hasPendingRequest: Boolean,
    shouldShowRationale: (String) -> Boolean,
): PermissionsOutcome {
    if (!hasPendingRequest) return PermissionsOutcome.Ignore
    if (result.isEmpty()) return PermissionsOutcome.ShowRetry

    val denied = requested.filter { result[it] != true }
    return when {
        denied.isEmpty() -> PermissionsOutcome.Start
        denied.any(shouldShowRationale) -> PermissionsOutcome.ShowRetry
        else -> PermissionsOutcome.ShowSettings
    }
}
