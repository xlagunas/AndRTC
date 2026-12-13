package cat.xlagunas.core.call

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** A call that is ringing: shared by the caller's call screen and the callee's notification. */
object RingingCall {
    /** How long an unanswered call rings. */
    val TIMEOUT: Duration = 45.seconds

    /** Id of the incoming call notification. */
    const val NOTIFICATION_ID = 0
}
