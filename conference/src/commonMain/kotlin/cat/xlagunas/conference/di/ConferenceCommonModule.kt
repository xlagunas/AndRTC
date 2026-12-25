package cat.xlagunas.conference.di

import cat.xlagunas.conference.data.ConferenceRepositoryImp
import cat.xlagunas.conference.domain.ConferenceRepository
import cat.xlagunas.conference.domain.LocalMediaControls
import cat.xlagunas.conference.video.ConferenceRenderers
import cat.xlagunas.core.di.Feature
import cat.xlagunas.core.network.HttpClientFactory
import cat.xlagunas.signaling.RoomSignaling
import cat.xlagunas.signaling.Signaling
import cat.xlagunas.signaling.data.mapper.MessageMapper
import cat.xlagunas.signaling.data.mapper.SessionMapper
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides
import kotlinx.serialization.json.Json
import kotlin.time.Clock

/**
 * What the graph of a call provides on every platform, with the views of the one scoped
 * [ConferenceRepositoryImp]. Each platform adds its `PeerEngine` and its `SignalingConnection`.
 */
@BindingContainer
class ConferenceCommonModule {
    @Provides
    fun provideRepository(repository: ConferenceRepositoryImp): ConferenceRepository = repository

    @Provides
    fun provideRenderers(repository: ConferenceRepositoryImp): ConferenceRenderers = repository

    @Provides
    fun provideMediaControls(repository: ConferenceRepositoryImp): LocalMediaControls = repository

    @Provides
    @Feature
    fun provideSignaling(signaling: RoomSignaling): Signaling = signaling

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

    /** The wall clock the call screen measures the call time with. */
    @Provides
    fun provideClock(): Clock = Clock.System

    // TODO PROBABLY THIS NEEDS TO GO UP IN THE APP GRAPH
    @Provides
    @Feature
    fun provideJson(): Json = HttpClientFactory.json
}
