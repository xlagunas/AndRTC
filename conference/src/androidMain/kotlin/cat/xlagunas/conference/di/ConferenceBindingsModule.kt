package cat.xlagunas.conference.di

import cat.xlagunas.conference.data.ConferenceRepositoryImp
import cat.xlagunas.conference.data.PeerEngine
import cat.xlagunas.conference.data.WebRtcPeerEngine
import cat.xlagunas.conference.domain.ConferenceRepository
import cat.xlagunas.conference.domain.LocalMediaControls
import cat.xlagunas.conference.video.ConferenceRenderers
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds

/** The Android WebRTC and the views of the one scoped [ConferenceRepositoryImp]. */
@BindingContainer
abstract class ConferenceBindingsModule {
    @Binds
    abstract fun bindPeerEngine(engine: WebRtcPeerEngine): PeerEngine

    @Binds
    abstract fun bindRepository(repository: ConferenceRepositoryImp): ConferenceRepository

    @Binds
    abstract fun bindRenderers(repository: ConferenceRepositoryImp): ConferenceRenderers

    @Binds
    abstract fun bindMediaControls(repository: ConferenceRepositoryImp): LocalMediaControls
}
