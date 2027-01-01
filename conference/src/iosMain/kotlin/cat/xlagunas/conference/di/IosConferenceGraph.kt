package cat.xlagunas.conference.di

import cat.xlagunas.call.CallRepository
import cat.xlagunas.call.IceServerRepository
import cat.xlagunas.conference.ConferenceSettings
import cat.xlagunas.conference.data.PeerEngine
import cat.xlagunas.conference.domain.CallTarget
import cat.xlagunas.conference.ui.ConferenceViewModel
import cat.xlagunas.core.di.Feature
import cat.xlagunas.core.scheduler.CoroutineDispatchers
import cat.xlagunas.signaling.SignalingConnection
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Includes
import dev.zacsweers.metro.Provides

/** What Swift brings to the calls. Every call gets a new engine and a new connection. */
interface NativeCalls {
    fun peerEngine(): PeerEngine

    /** The connection to the signaling server at [url], not started yet. */
    fun signalingConnection(url: String): SignalingConnection
}

/** What a call needs from the app. The application graph implements it. */
interface IosConferenceDependencies {
    fun callRepository(): CallRepository

    fun iceServerRepository(): IceServerRepository

    fun coroutineDispatchers(): CoroutineDispatchers
}

/** The graph of one call on iOS. */
@DependencyGraph(bindingContainers = [ConferenceCommonModule::class, IosConferenceModule::class])
@Feature
interface IosConferenceGraph {
    val viewModel: ConferenceViewModel

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(
            @Includes dependencies: IosConferenceDependencies,
            @Provides target: CallTarget,
            @Provides settings: ConferenceSettings,
            @Provides nativeCalls: NativeCalls,
        ): IosConferenceGraph
    }
}

@BindingContainer
class IosConferenceModule {
    @Provides
    @Feature
    fun providePeerEngine(nativeCalls: NativeCalls): PeerEngine = nativeCalls.peerEngine()

    @Provides
    @Feature
    fun provideSignalingConnection(
        nativeCalls: NativeCalls,
        settings: ConferenceSettings,
    ): SignalingConnection = nativeCalls.signalingConnection(settings.websocketUrl)
}
