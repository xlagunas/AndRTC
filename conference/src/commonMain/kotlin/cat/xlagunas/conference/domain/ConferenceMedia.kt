package cat.xlagunas.conference.domain

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized

/**
 * Media bookkeeping of one conference.
 *
 * The local video and audio are opened once, on first use, and shared by every peer connection:
 * opening the camera again for each peer makes the previous capture session fail. Each remote
 * peer gets its own video sink, so every peer renders to its own view.
 */
class ConferenceMedia<V : LocalVideo, A : LocalAudio, S : RemoteVideoSink>(
    private val openLocalVideo: () -> V?,
    private val openLocalAudio: () -> A?,
    private val newRemoteSink: () -> S,
) {
    private val lock = SynchronizedObject()
    private var localVideo: V? = null
    private var localVideoOpened = false
    private var localAudio: A? = null
    private var localAudioOpened = false
    private var released = false
    private val remoteSinks = LinkedHashMap<String, S>()

    /** Returns the shared local video, opening it the first time; null without a camera or once released. */
    fun localVideo(): V? =
        synchronized(lock) {
            if (!localVideoOpened && !released) {
                localVideoOpened = true
                localVideo = openLocalVideo()
            }
            localVideo
        }

    /** Returns the shared local audio, opening it the first time; null without a microphone or once released. */
    fun localAudio(): A? =
        synchronized(lock) {
            if (!localAudioOpened && !released) {
                localAudioOpened = true
                localAudio = openLocalAudio()
            }
            localAudio
        }

    /** Returns the shared local media of the kinds in [request]; the others are null and not opened. */
    fun localMedia(request: MediaRequest): LocalMedia<V, A> =
        synchronized(lock) {
            LocalMedia(
                video = if (request.video) localVideo() else null,
                audio = if (request.audio) localAudio() else null,
            )
        }

    /**
     * Runs [block] with the local media opened so far, without opening anything; both are null once
     * released. It runs under the same lock as [release], so the media it gets is never disposed meanwhile.
     */
    fun withOpenedLocalMedia(block: (LocalMedia<V, A>) -> Unit) {
        synchronized(lock) {
            block(LocalMedia(video = localVideo, audio = localAudio))
        }
    }

    /** Returns the sink for [peerId]'s remote video, creating it the first time. */
    fun remoteSink(peerId: String): S = synchronized(lock) { remoteSinks.getOrPut(peerId) { newRemoteSink() } }

    /** Detaches and forgets [peerId]'s remote sink. */
    fun removePeer(peerId: String) {
        synchronized(lock) {
            remoteSinks.remove(peerId)?.detach()
        }
    }

    /** Detaches every remote sink and disposes the local video and audio. Nothing is opened again afterwards. */
    fun release() {
        synchronized(lock) {
            released = true
            remoteSinks.values.forEach { it.detach() }
            remoteSinks.clear()
            localVideo?.dispose()
            localVideo = null
            localAudio?.dispose()
            localAudio = null
        }
    }
}

/** The local media sent to a peer: only the requested kinds, null when not requested or unavailable. */
data class LocalMedia<V, A>(val video: V?, val audio: A?)
