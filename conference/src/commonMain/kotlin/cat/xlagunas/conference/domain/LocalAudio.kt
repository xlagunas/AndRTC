package cat.xlagunas.conference.domain

/** The local microphone audio of a conference. */
interface LocalAudio {
    /** Mutes or unmutes the audio sent to every peer. */
    fun setEnabled(enabled: Boolean)

    /** Stops the capture and frees the microphone. */
    fun dispose()
}
