package cat.xlagunas.conference.ui

import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cat.xlagunas.conference.domain.ConferenceRepository
import cat.xlagunas.conference.domain.model.ProxyVideoSink
import cat.xlagunas.core.scheduler.CoroutineDispatchers
import cat.xlagunas.signaling.domain.AnswerMessage
import cat.xlagunas.signaling.domain.IceCandidateMessage
import cat.xlagunas.signaling.domain.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import timber.log.Timber
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject

class ConferenceViewModel
    @Inject
    constructor(
        private val conferenceRepository: ConferenceRepository,
        private val eglContext: EglBase.Context,
        private val signaling: cat.xlagunas.signaling.Signaling,
        private val roomId: String,
        private val dispatchers: CoroutineDispatchers,
    ) : ViewModel() {
        val conferenceAttendees by lazy { MutableLiveData<Int>() }
        val localStream by lazy { MutableLiveData<ProxyVideoSink>() }
        val remoteStream by lazy { MutableLiveData<ProxyVideoSink>() }
        val requestedMedia = MutableLiveData<MediaConstraints>()

        fun getEGLContext(): EglBase.Context {
            return eglContext
        }

        private val totalConnectedUsers = AtomicInteger()

        private val iceCandidateChannel = Channel<Pair<Session, IceCandidate>>(0)

        fun onStart(userConstraints: MediaConstraints) {
            viewModelScope.launch(dispatchers.io) {
                // Listen to remote candidates and send local ones from the start, once for every peer:
                // a peer trickles its candidates right after its offer or answer, and Socket.IO drops
                // the ones that arrive while nobody is listening.
                handleIncomingIceCandidateRequests()
                consumeIceCandidates()

                handleIncomingOfferRequests(userConstraints)

                handleIncomingAnswerRequests()

                handleIncomingUsers(userConstraints)

                conferenceRepository.joinRoom(roomId)
            }

            localStream.postValue(conferenceRepository.getLocalRenderer())
            remoteStream.postValue(conferenceRepository.getRemoteRenderer())
        }

        private fun CoroutineScope.handleIncomingUsers(userConstraints: MediaConstraints) {
            conferenceRepository.onNewUser()
                .onEach { session -> createPeerConnection(session) }
                .flatMapMerge { conferenceRepository.createOffer(it, userConstraints) }
                .onEach {
                    conferenceAttendees.postValue(totalConnectedUsers.incrementAndGet())
                    signaling.sendOffer(
                        cat.xlagunas.signaling.domain.OfferMessage(
                            it.first,
                            it.second,
                        ),
                    )
                }
                .catch { Timber.e(it) }
                .launchIn(this)
        }

        private fun CoroutineScope.handleIncomingAnswerRequests() {
            signaling.onReceiveAnswer()
                .onEach { conferenceRepository.handleRemoteAnswer(it.receiver, it.answer) }
                .launchIn(this)
        }

        private fun CoroutineScope.handleIncomingIceCandidateRequests() {
            signaling.onReceiveIceCandidate()
                .onEach {
                    conferenceRepository.addIceCandidate(it.receiver, it.iceCandidate)
                }.launchIn(this)
        }

        private fun CoroutineScope.handleIncomingOfferRequests(userConstraints: MediaConstraints) {
            signaling.onReceiveOffer()
                .onEach { offer -> createPeerConnection(offer.receiver) }
                .flatMapMerge {
                    conferenceRepository.handleRemoteOffer(
                        it.receiver,
                        userConstraints,
                        it.offer,
                    )
                }
                .onEach {
                    signaling.sendAnswer(
                        AnswerMessage(
                            it.first,
                            it.second,
                        ),
                    )
                }
                .launchIn(this)
        }

        private fun CoroutineScope.createPeerConnection(session: Session) {
            conferenceRepository.createPeerConnection(session) {
                launch { iceCandidateChannel.send(it) }
            }
        }

        private fun CoroutineScope.consumeIceCandidates() {
            launch {
                iceCandidateChannel.consumeEach {
                    signaling.sendIceCandidate(
                        IceCandidateMessage(
                            it.first,
                            it.second,
                        ),
                    )
                }
            }
        }

        override fun onCleared() {
            conferenceRepository.logoutRoom()
        }
    }
