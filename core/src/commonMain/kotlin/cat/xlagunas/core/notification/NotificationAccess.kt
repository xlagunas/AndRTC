package cat.xlagunas.core.notification

/** What the system lets the app notify. Each platform implements it. */
interface NotificationAccess {
    /** Whether incoming calls can be shown right now. */
    fun areEnabled(): Boolean

    /** Whether the system has a runtime permission for notifications that is not granted yet. */
    fun needsPermission(): Boolean
}
