package cat.xlagunas.conference.domain

/** The local microphone audio of a conference. */
interface LocalAudio {
    /** Stops the capture and frees the microphone. */
    fun dispose()
}
