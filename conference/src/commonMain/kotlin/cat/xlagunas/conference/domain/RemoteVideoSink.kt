package cat.xlagunas.conference.domain

/** Where one remote peer's video is delivered. */
interface RemoteVideoSink {
    /** Stops delivering video; the sink is not used again. */
    fun detach()
}
