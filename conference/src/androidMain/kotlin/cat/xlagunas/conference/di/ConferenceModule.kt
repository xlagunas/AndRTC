package cat.xlagunas.conference.di

import android.app.Application
import cat.xlagunas.conference.ConferenceSettings
import cat.xlagunas.conference.data.PeerConnectionDataSource
import cat.xlagunas.conference.data.SocketIOConnection
import cat.xlagunas.core.di.Feature
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.signaling.RoomSignaling
import cat.xlagunas.signaling.Signaling
import cat.xlagunas.signaling.SignalingConnection
import cat.xlagunas.signaling.data.mapper.MessageMapper
import cat.xlagunas.signaling.data.mapper.SessionMapper
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.audio.AudioDeviceModule
import org.webrtc.audio.JavaAudioDeviceModule
import kotlin.time.Clock

@BindingContainer
class ConferenceModule {
    @Provides
    @Feature
    fun provideSignaling(signaling: RoomSignaling): Signaling = signaling

    @Provides
    @Feature
    fun provideSignalingConnection(
        settings: ConferenceSettings,
        okHttpClient: OkHttpClient,
    ): SignalingConnection = SocketIOConnection(settings.websocketUrl, okHttpClient)

    @Provides
    @Feature
    fun provideMessageMapper(json: Json): MessageMapper {
        return MessageMapper(json)
    }

    @Provides
    @Feature
    fun provideSessionMapper(json: Json): SessionMapper {
        return SessionMapper(json)
    }

    @Provides
    @Feature
    fun provideEglContext(): EglBase.Context {
        return EglBase.create().eglBaseContext
    }

    @Provides
    @Feature
    fun providePeerConnectionFactory(
        context: EglBase.Context,
        initOptions: PeerConnectionFactory.InitializationOptions,
        audioDeviceModule: AudioDeviceModule,
    ): PeerConnectionFactory {
        PeerConnectionFactory.initialize(initOptions)

        PeerConnectionFactory.Options()

        return PeerConnectionFactory.builder()
            .setOptions(PeerConnectionFactory.Options())
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(context, true, true))
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(context))
            .setAudioDeviceModule(audioDeviceModule)
            .createPeerConnectionFactory()
    }

    @Provides
    fun provideAudioDeviceModule(application: Application): AudioDeviceModule {
        return JavaAudioDeviceModule.builder(application)
//                .setSamplesReadyCallback(saveRecordedAudioToFile)
            .setUseHardwareAcousticEchoCanceler(true)
            .setUseHardwareNoiseSuppressor(true)
            .createAudioDeviceModule()
    }

    @Provides
    fun providePeerConnectionFactoryInitialisingOptions(application: Application): PeerConnectionFactory.InitializationOptions {
        return PeerConnectionFactory.InitializationOptions.builder(application)
            .setEnableInternalTracer(true)
            .createInitializationOptions()
    }

    @Provides
    fun provideRTCConfiguration(): PeerConnection.RTCConfiguration {
        return PeerConnection.RTCConfiguration(provideGoogleTurnServers())
            .also {
                it.tcpCandidatePolicy = PeerConnection.TcpCandidatePolicy.DISABLED
                it.bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
                it.rtcpMuxPolicy = PeerConnection.RtcpMuxPolicy.REQUIRE
                it.continualGatheringPolicy =
                    PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
                it.keyType = PeerConnection.KeyType.ECDSA
                // enableDtlsSrtp removed in modern WebRTC — DTLS-SRTP is always enabled now.
                it.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            }
    }

    private fun provideGoogleTurnServers(): List<PeerConnection.IceServer> {
        return listOf(
            PeerConnection.IceServer.builder("stun:[2a00:1450:400c:c06::7f]:19302")
                .setTlsCertPolicy(PeerConnection.TlsCertPolicy.TLS_CERT_POLICY_SECURE)
                .createIceServer(),
            PeerConnection.IceServer.builder("stun:66.102.1.127:19302")
                .setTlsCertPolicy(PeerConnection.TlsCertPolicy.TLS_CERT_POLICY_SECURE)
                .createIceServer(),
            PeerConnection.IceServer.builder("turn:74.125.140.127:19305?transport=udp")
                .setUsername("CJ73qeMFEgYNfwosX/EYzc/s6OMTIICjBQ")
                .setPassword("SBi08lceLMsFWYdAQsT0XDnW4i4=")
                .setTlsCertPolicy(PeerConnection.TlsCertPolicy.TLS_CERT_POLICY_SECURE)
                .createIceServer(),
            PeerConnection.IceServer.builder("turn:[2a00:1450:400c:c08::7f]:19305?transport=udp")
                .setUsername("CJ73qeMFEgYNfwosX/EYzc/s6OMTIICjBQ")
                .setPassword("SBi08lceLMsFWYdAQsT0XDnW4i4=")
                .setTlsCertPolicy(PeerConnection.TlsCertPolicy.TLS_CERT_POLICY_SECURE)
                .createIceServer(),
            PeerConnection.IceServer.builder("turn:74.125.140.127:19305?transport=tcp")
                .setUsername("CJ73qeMFEgYNfwosX/EYzc/s6OMTIICjBQ")
                .setPassword("SBi08lceLMsFWYdAQsT0XDnW4i4==")
                .setTlsCertPolicy(PeerConnection.TlsCertPolicy.TLS_CERT_POLICY_SECURE)
                .createIceServer(),
            PeerConnection.IceServer.builder("turn:[2a00:1450:400c:c08::7f]:19305?transport=tcp")
                .setUsername("CJ73qeMFEgYNfwosX/EYzc/s6OMTIICjBQ")
                .setPassword("SBi08lceLMsFWYdAQsT0XDnW4i4==")
                .setTlsCertPolicy(PeerConnection.TlsCertPolicy.TLS_CERT_POLICY_SECURE)
                .createIceServer(),
        )
    }

    /** The wall clock the call screen measures the call time with. */
    @Provides
    fun provideClock(): Clock = Clock.System

    // TODO PROBABLY THIS NEEDS TO GO UP IN THE APP GRAPH
    @Provides
    @Feature
    fun provideJson(): Json = HttpClientFactory.json

    @Provides
    @Feature
    fun providePeerConnectionDataSource(
        peerConnectionFactory: PeerConnectionFactory,
        rtcConfiguration: PeerConnection.RTCConfiguration,
    ): PeerConnectionDataSource {
        return PeerConnectionDataSource(peerConnectionFactory, rtcConfiguration)
    }
}
