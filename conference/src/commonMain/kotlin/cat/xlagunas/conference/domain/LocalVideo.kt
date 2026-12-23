package cat.xlagunas.conference.domain

/** The local camera video of a conference. */
interface LocalVideo {
    /** Turns the video sent to every peer on or off; the capture keeps running. */
    fun setEnabled(enabled: Boolean)

    /** Switches to the camera facing the other way; a no-op with a single camera. */
    fun switchCamera()

    /** Stops the capture and frees the camera. */
    fun dispose()
}
