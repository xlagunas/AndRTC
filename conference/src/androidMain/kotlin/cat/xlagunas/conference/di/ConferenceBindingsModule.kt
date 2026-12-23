package cat.xlagunas.conference.di

import cat.xlagunas.conference.data.ConferenceRepositoryImp
import cat.xlagunas.conference.domain.ConferenceRepository
import cat.xlagunas.conference.domain.LocalMediaControls
import cat.xlagunas.conference.video.ConferenceRenderers
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds

/** The views of the one scoped [ConferenceRepositoryImp]. */
@BindingContainer
abstract class ConferenceBindingsModule {
    @Binds
    abstract fun bindRepository(repository: ConferenceRepositoryImp): ConferenceRepository

    @Binds
    abstract fun bindRenderers(repository: ConferenceRepositoryImp): ConferenceRenderers

    @Binds
    abstract fun bindMediaControls(repository: ConferenceRepositoryImp): LocalMediaControls
}
