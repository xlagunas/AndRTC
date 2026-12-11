package cat.xlagunas.conference.di

import cat.xlagunas.conference.data.ConferenceRenderers
import cat.xlagunas.conference.data.ConferenceRepositoryImp
import cat.xlagunas.conference.domain.ConferenceRepository
import cat.xlagunas.conference.domain.LocalMediaControls
import dagger.Binds
import dagger.Module

/** The views of the one scoped [ConferenceRepositoryImp]. */
@Module
abstract class ConferenceBindingsModule {
    @Binds
    abstract fun bindRepository(repository: ConferenceRepositoryImp): ConferenceRepository

    @Binds
    abstract fun bindRenderers(repository: ConferenceRepositoryImp): ConferenceRenderers

    @Binds
    abstract fun bindMediaControls(repository: ConferenceRepositoryImp): LocalMediaControls
}
