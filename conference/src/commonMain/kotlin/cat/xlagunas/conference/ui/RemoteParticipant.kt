package cat.xlagunas.conference.ui

import cat.xlagunas.conference.video.CallVideo

/** A remote peer in the conference and its video. */
data class RemoteParticipant(
    val sessionId: String,
    val video: CallVideo,
)
