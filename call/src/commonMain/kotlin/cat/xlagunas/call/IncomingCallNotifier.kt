package cat.xlagunas.call

import cat.xlagunas.core.persistence.db.FriendEntity

/** Tells the user that a call is ringing: a notification on Android. */
interface IncomingCallNotifier {
    /** Shows the call to the room [callId]. [caller] is null when it is not known who calls. */
    suspend fun showIncomingCall(
        callId: String,
        caller: FriendEntity?,
    )
}
