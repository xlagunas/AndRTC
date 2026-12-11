package cat.xlagunas.conference.ui

/** Which explanation the permissions screen shows. [savedValue] is what gets persisted. */
internal enum class PermissionsScreenMode(val savedValue: String) {
    Explain("explain"),
    Settings("settings"),
}

/**
 * The permissions screen mode after [this] outcome. [PermissionsOutcome.Start] hides the
 * screen, [PermissionsOutcome.Ignore] keeps [current] as it is.
 */
internal fun PermissionsOutcome.nextScreenMode(current: PermissionsScreenMode?): PermissionsScreenMode? =
    when (this) {
        PermissionsOutcome.Start -> null
        PermissionsOutcome.ShowRetry -> PermissionsScreenMode.Explain
        PermissionsOutcome.ShowSettings -> PermissionsScreenMode.Settings
        PermissionsOutcome.Ignore -> current
    }

/** The mode stored under [value], or null when [value] is absent or unknown. */
internal fun permissionsScreenModeFromSaved(value: String?): PermissionsScreenMode? =
    PermissionsScreenMode.entries.firstOrNull { it.savedValue == value }

/**
 * The permissions screen mode when the call starts: none when [allGranted] (the call starts at
 * once), otherwise the explanation before the system request.
 */
internal fun initialPermissionsScreenMode(allGranted: Boolean): PermissionsScreenMode? =
    if (allGranted) null else PermissionsScreenMode.Explain
