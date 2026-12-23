package cat.xlagunas.conference.domain

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized

/**
 * Remote ICE candidates waiting for their peer connection to have a remote description.
 *
 * WebRTC rejects a candidate added before the remote description is set, but the remote peer
 * trickles its candidates right after its offer or answer, so they can arrive before ours is
 * applied. Candidates are kept per peer, so peers that join later are handled the same way.
 */
class PendingIceCandidates<C> {
    private val lock = SynchronizedObject()
    private val readyPeers = mutableSetOf<String>()
    private val queuedCandidates = mutableMapOf<String, MutableList<C>>()

    /**
     * Returns true when [peerId] already has a remote description and [candidate] can be applied
     * now; otherwise queues it until [markReady] and returns false.
     */
    fun add(
        peerId: String,
        candidate: C,
    ): Boolean =
        synchronized(lock) {
            if (peerId in readyPeers) return@synchronized true
            queuedCandidates.getOrPut(peerId) { mutableListOf() } += candidate
            false
        }

    /** Marks [peerId] as having a remote description and returns its queued candidates, in arrival order. */
    fun markReady(peerId: String): List<C> =
        synchronized(lock) {
            readyPeers += peerId
            queuedCandidates.remove(peerId).orEmpty()
        }

    /** Forgets [peerId]: its queued candidates and whether it had a remote description. */
    fun remove(peerId: String) {
        synchronized(lock) {
            readyPeers -= peerId
            queuedCandidates.remove(peerId)
        }
    }
}
