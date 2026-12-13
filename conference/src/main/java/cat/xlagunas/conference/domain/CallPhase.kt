package cat.xlagunas.conference.domain

import kotlin.time.Instant

/** Where a call is: Creating (outgoing only) → Ringing → InCall → Ended. */
sealed interface CallPhase {
    /** The call is being created on the backend. */
    data object Creating : CallPhase

    /** In the room, waiting for the other side. */
    data object Ringing : CallPhase

    /** Talking since [startedAt]. */
    data class InCall(val startedAt: Instant) : CallPhase

    data class Ended(val reason: EndReason) : CallPhase
}

enum class EndReason { HungUp, PeerLeft, Failed, NoAnswer }
