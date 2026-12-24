package cat.xlagunas.core.notification

/** What a UI asks the system about notifications. [NotificationAccess] answers with the last known state. */
interface NotificationPermission {
    /** Reads the state from the system: the person can change it in the settings at any time. */
    suspend fun refresh()

    /** Shows the system's question and returns once it is answered, whatever the answer. */
    suspend fun request()

    /** Opens the notification settings of this app. */
    fun openSettings()
}
