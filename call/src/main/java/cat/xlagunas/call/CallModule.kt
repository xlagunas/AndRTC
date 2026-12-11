package cat.xlagunas.call

import androidx.lifecycle.ViewModel
import cat.xlagunas.core.di.ViewModelKey
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap

/** The call confirmation screen; the repository comes from [CallDataModule] in the parent graph. */
@Module
class CallModule {
    @Provides
    @IntoMap
    @ViewModelKey(CallViewModel::class)
    fun provideProfileViewModel(callViewModel: CallViewModel): ViewModel {
        return callViewModel
    }
}
