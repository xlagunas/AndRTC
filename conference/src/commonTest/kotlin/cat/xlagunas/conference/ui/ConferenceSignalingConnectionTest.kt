package cat.xlagunas.conference.ui

import androidx.lifecycle.ViewModelStore
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import cat.xlagunas.conference.domain.CallTarget
import cat.xlagunas.conference.domain.MediaRequest
import cat.xlagunas.conference.domain.PeerStatus
import cat.xlagunas.signaling.data.UserSession
import cat.xlagunas.test.utils.CoreTestRule
import cat.xlagunas.test.utils.http.FakeBackend
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

/** The signaling connection lives as long as the call. */
class ConferenceSignalingConnectionTest {
    private val rule = CoreTestRule()

    private val backend = FakeBackend()

    private val harness = ConferenceCoreHarness(backend, rule)
    private val signaling = harness.signaling
    private val repository = harness.repository
    private val viewModel by lazy { harness.viewModel(CallTarget.Incoming("room")) }
    private val media = MediaRequest(audio = true, video = true)
    private val joiner = UserSession("joiner")
    private val third = UserSession("third")

    private fun callTest(test: () -> Unit) =
        rule.wrap {
            backend.wrap {
                try {
                    test()
                } finally {
                    harness.close()
                }
            }
        }

    @Test
    fun givenACallNotStarted_whenCreated_thenDoesNotConnect() =
        callTest {
            assertThat(signaling.connectionEvents).isEmpty()
        }

    @Test
    fun givenACall_whenStartedAndHungUp_thenConnectsAndDisconnects() =
        callTest {
            runTest(rule.testDispatcher) {
                viewModel.onStart(media)
                assertThat(signaling.connectionEvents).containsExactly("connect")

                viewModel.hangUp()

                assertThat(signaling.connectionEvents).containsExactly("connect", "disconnect")
            }
        }

    @Test
    fun givenARunningCall_whenTheScreenIsClosedForGood_thenDisconnects() =
        callTest {
            runTest(rule.testDispatcher) {
                val store = ViewModelStore().apply { put("call", viewModel) }
                viewModel.onStart(media)

                store.clear()

                assertThat(signaling.connectionEvents).containsExactly("connect", "disconnect")
            }
        }

    @Test
    fun givenNobodyInTheCall_whenTheConnectionIsBack_thenJoinsTheRoomAgain() =
        callTest {
            runTest(rule.testDispatcher) {
                viewModel.onStart(media)

                signaling.reconnections.receive(Unit)

                assertThat(repository.joinedRooms).containsExactly("room", "room")
                viewModel.hangUp()
            }
        }

    @Test
    fun givenAPeerInTheCall_whenTheConnectionIsBack_thenDoesNotJoinAgain() =
        callTest {
            runTest(rule.testDispatcher) {
                viewModel.onStart(media)
                signaling.newSession.receive(joiner)

                signaling.reconnections.receive(Unit)

                assertThat(repository.joinedRooms).containsExactly("room")
                viewModel.hangUp()
            }
        }

    @Test
    fun givenAMultiPartyCallLeftEmpty_whenTheConnectionIsBack_thenJoinsTheRoomAgain() =
        callTest {
            runTest(rule.testDispatcher) {
                viewModel.onStart(media)
                listOf(joiner, third).forEach(signaling.newSession::receive)
                listOf(joiner, third).forEach { repository.reportStatus(it, PeerStatus.FAILED) }

                signaling.reconnections.receive(Unit)

                assertThat(repository.joinedRooms).containsExactly("room", "room")
                viewModel.hangUp()
            }
        }

    /** The network drops and comes back: the socket may be back before WebRTC gives the peers up. */
    @Test
    fun givenAMultiPartyCall_whenThePeersAreLostAfterTheConnectionIsBack_thenJoinsTheRoomAgainOnce() =
        callTest {
            runTest(rule.testDispatcher) {
                viewModel.onStart(media)
                listOf(joiner, third).forEach(signaling.newSession::receive)
                signaling.reconnections.receive(Unit)

                repository.reportStatus(joiner, PeerStatus.FAILED)
                assertThat(repository.joinedRooms).containsExactly("room")
                repository.reportStatus(third, PeerStatus.FAILED)

                assertThat(repository.joinedRooms).containsExactly("room", "room")
                viewModel.hangUp()
            }
        }

    @Test
    fun givenAOneToOneCall_whenThePeerIsLostAfterTheConnectionIsBack_thenEndsWithoutJoiningAgain() =
        callTest {
            runTest(rule.testDispatcher) {
                viewModel.onStart(media)
                signaling.newSession.receive(joiner)
                signaling.reconnections.receive(Unit)

                repository.reportStatus(joiner, PeerStatus.FAILED)

                assertThat(repository.joinedRooms).containsExactly("room")
                assertThat(signaling.connectionEvents).containsExactly("connect", "disconnect")
            }
        }

    @Test
    fun givenAnEndedCall_whenTheConnectionIsBack_thenDoesNotJoinAgain() =
        callTest {
            runTest(rule.testDispatcher) {
                viewModel.onStart(media)
                viewModel.hangUp()

                signaling.reconnections.receive(Unit)

                assertThat(repository.joinedRooms).containsExactly("room")
            }
        }
}
