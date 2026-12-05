package cat.xlagunas.call

import androidx.lifecycle.ViewModel
import cat.xlagunas.core.di.ViewModelKey
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import io.ktor.client.HttpClient

@Module
class CallModule {
    @Provides
    fun provideCallRepository(callRepository: CallRepositoryImpl): CallRepository {
        return callRepository
    }

    @Provides
    fun provideCallApi(client: HttpClient): CallApi = CallApi(client)

    @Provides
    @IntoMap
    @ViewModelKey(CallViewModel::class)
    fun provideProfileViewModel(callViewModel: CallViewModel): ViewModel {
        return callViewModel
    }
}
