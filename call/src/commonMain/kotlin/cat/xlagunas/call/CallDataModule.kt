package cat.xlagunas.call

import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides
import io.ktor.client.HttpClient

/** The call data layer, installed in the application graph so the conference screen can create calls. */
@BindingContainer
class CallDataModule {
    @Provides
    fun provideCallRepository(impl: CallRepositoryImpl): CallRepository = impl

    @Provides
    fun provideIceServerRepository(impl: IceServerRepositoryImpl): IceServerRepository = impl

    @Provides
    fun provideCallApi(client: HttpClient): CallApi = CallApi(client)
}
