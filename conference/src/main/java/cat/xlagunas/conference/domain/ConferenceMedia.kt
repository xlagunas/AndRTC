package cat.xlagunas.conference.domain

import cat.xlagunas.conference.domain.model.ProxyVideoSink

/**
 * Media bookkeeping of one conference.
 *
 * The local video is opened once, on first use, and shared by every peer connection: opening the
 * camera again for each peer makes the previous capture session fail. Each remote peer gets its
 * own video sink, so every peer renders to its own view.
 */
class ConferenceMedia<V : LocalVideo>(
    private val openLocalVideo: () -> V?,
) {
    private var localVideo: V? = null
    private var localVideoOpened = false
    private var released = false
    private val remoteSinks = LinkedHashMap<String, ProxyVideoSink>()

    /** Returns the shared local video, opening it the first time; null without a camera or once released. */
    @Synchronized
    fun localVideo(): V? {
        if (!localVideoOpened && !released) {
            localVideoOpened = true
            localVideo = openLocalVideo()
        }
        return localVideo
    }

    /** Returns the sink for [peerId]'s remote video, creating it the first time. */
    @Synchronized
    fun remoteSink(peerId: String): ProxyVideoSink = remoteSinks.getOrPut(peerId) { ProxyVideoSink() }

    /** Detaches and forgets [peerId]'s remote sink. */
    @Synchronized
    fun removePeer(peerId: String) {
        remoteSinks.remove(peerId)?.setTarget(null)
    }

    /** Detaches every remote sink and disposes the local video. Nothing is opened again afterwards. */
    @Synchronized
    fun release() {
        released = true
        remoteSinks.values.forEach { it.setTarget(null) }
        remoteSinks.clear()
        localVideo?.dispose()
        localVideo = null
    }
}
