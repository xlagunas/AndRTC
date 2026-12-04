package cat.xlagunas.conference.domain

/** The local camera video of a conference. */
interface LocalVideo {
    /** Stops the capture and frees the camera. */
    fun dispose()
}
