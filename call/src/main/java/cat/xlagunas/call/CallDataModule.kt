package cat.xlagunas.call

import dagger.Module
import dagger.Provides
import io.ktor.client.HttpClient

/** The call data layer, installed in the application graph so the conference screen can create calls. */
@Module
class CallDataModule {
    @Provides
    fun provideCallRepository(impl: CallRepositoryImpl): CallRepository = impl

    @Provides
    fun provideCallApi(client: HttpClient): CallApi = CallApi(client)
}
