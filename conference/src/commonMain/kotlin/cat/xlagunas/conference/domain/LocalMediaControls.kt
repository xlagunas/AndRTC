package cat.xlagunas.conference.domain

/** Local-only controls of the shared local media; the remote peers are not told. */
interface LocalMediaControls {
    /** Mutes or unmutes the local microphone track sent to every peer. */
    fun setMicrophoneEnabled(enabled: Boolean)

    /** Turns the local camera track sent to every peer on or off; the capture keeps running. */
    fun setCameraEnabled(enabled: Boolean)

    /** Switches to the camera facing the other way; a no-op with a single camera. */
    fun switchCamera()
}
