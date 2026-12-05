package cat.xlagunas.conference.ui

import cat.xlagunas.conference.domain.model.ProxyVideoSink

/** A remote peer in the conference and the sink its video arrives at. */
data class RemoteParticipant(
    val sessionId: String,
    val videoSink: ProxyVideoSink,
)
