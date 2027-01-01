package cat.xlagunas.conference.di

import android.app.Application
import cat.xlagunas.conference.ConferenceSettings
import cat.xlagunas.conference.data.SocketIOConnection
import cat.xlagunas.core.di.Feature
import cat.xlagunas.signaling.SignalingConnection
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides
import okhttp3.OkHttpClient
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.audio.AudioDeviceModule
import org.webrtc.audio.JavaAudioDeviceModule

@BindingContainer
class ConferenceModule {
    @Provides
    @Feature
    fun provideSignalingConnection(
        settings: ConferenceSettings,
        okHttpClient: OkHttpClient,
    ): SignalingConnection = SocketIOConnection(settings.websocketUrl, okHttpClient)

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

    /** Without ICE servers: each peer connection gets the ones of its call. */
    @Provides
    fun provideRTCConfiguration(): PeerConnection.RTCConfiguration {
        return PeerConnection.RTCConfiguration(emptyList())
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
}
