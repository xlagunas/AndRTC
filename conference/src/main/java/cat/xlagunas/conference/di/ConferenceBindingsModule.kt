package cat.xlagunas.conference.di

import cat.xlagunas.conference.data.ConferenceRenderers
import cat.xlagunas.conference.data.ConferenceRepositoryImp
import cat.xlagunas.conference.domain.ConferenceRepository
import dagger.Binds
import dagger.Module

/** Both views of the one scoped [ConferenceRepositoryImp]. */
@Module
abstract class ConferenceBindingsModule {
    @Binds
    abstract fun bindRepository(repository: ConferenceRepositoryImp): ConferenceRepository

    @Binds
    abstract fun bindRenderers(repository: ConferenceRepositoryImp): ConferenceRenderers
}
