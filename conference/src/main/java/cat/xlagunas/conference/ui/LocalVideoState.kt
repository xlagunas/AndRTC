package cat.xlagunas.conference.ui

import cat.xlagunas.conference.data.ProxyVideoSink

/** The local camera video of the conference. */
sealed interface LocalVideoState {
    /** The conference has not started: there is no local video to show. */
    data object Idle : LocalVideoState

    /** The conference started: [sink] carries the local video. */
    data class Ready(val sink: ProxyVideoSink) : LocalVideoState
}
