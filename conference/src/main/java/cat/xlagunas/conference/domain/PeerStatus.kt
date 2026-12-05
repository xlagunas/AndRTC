package cat.xlagunas.conference.domain

/** Connection state of one remote peer, as reported by its peer connection. */
enum class PeerStatus {
    CONNECTED,

    /** Media stopped flowing; it may recover, or the peer may have left. */
    DISCONNECTED,
    FAILED,
    CLOSED,
}
