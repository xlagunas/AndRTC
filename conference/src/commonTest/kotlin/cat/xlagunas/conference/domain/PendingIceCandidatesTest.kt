package cat.xlagunas.conference.domain

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test

class PendingIceCandidatesTest {
    private val pending = PendingIceCandidates<String>()

    @Test
    fun givenPeerWithoutRemoteDescription_whenCandidatesArrive_thenTheyAreQueued() {
        assertThat(pending.add("peer", "candidate-1")).isFalse()
        assertThat(pending.add("peer", "candidate-2")).isFalse()

        assertThat(pending.markReady("peer")).containsExactly("candidate-1", "candidate-2")
    }

    @Test
    fun givenPeerWithRemoteDescription_whenCandidateArrives_thenItCanBeAppliedRightAway() {
        pending.markReady("peer")

        assertThat(pending.add("peer", "candidate-1")).isTrue()
        assertThat(pending.markReady("peer")).isEmpty()
    }

    @Test
    fun givenQueuedCandidates_whenPeerIsMarkedReadyTwice_thenTheyAreReturnedOnlyOnce() {
        pending.add("peer", "candidate-1")

        assertThat(pending.markReady("peer")).containsExactly("candidate-1")
        assertThat(pending.markReady("peer")).isEmpty()
    }

    @Test
    fun givenSeveralPeers_whenOnlyOneIsReady_thenTheOthersKeepTheirCandidatesQueued() {
        pending.add("first", "first-candidate")
        pending.add("second", "second-candidate")

        assertThat(pending.markReady("first")).containsExactly("first-candidate")
        assertThat(pending.add("second", "second-candidate-2")).isFalse()
        assertThat(pending.markReady("second")).containsExactly("second-candidate", "second-candidate-2")
    }

    @Test
    fun givenPeersInTheCall_whenAnotherPeerJoinsLater_thenItsCandidatesAreQueuedUntilItIsReady() {
        pending.markReady("first")
        pending.markReady("second")

        assertThat(pending.add("late", "late-candidate")).isFalse()
        assertThat(pending.add("first", "first-candidate")).isTrue()
        assertThat(pending.markReady("late")).containsExactly("late-candidate")
        assertThat(pending.add("late", "late-candidate-2")).isTrue()
    }

    @Test
    fun givenAPeerThatLeft_whenItIsRemoved_thenItsQueuedCandidatesAndReadinessAreDropped() {
        pending.markReady("gone")
        pending.add("queued", "queued-candidate")

        pending.remove("gone")
        pending.remove("queued")

        assertThat(pending.add("gone", "late-candidate")).isFalse()
        assertThat(pending.markReady("queued")).isEmpty()
        assertThat(pending.markReady("gone")).containsExactly("late-candidate")
    }
}
