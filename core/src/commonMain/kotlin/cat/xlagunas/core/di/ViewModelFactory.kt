package cat.xlagunas.core.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import dev.zacsweers.metro.Inject
import kotlin.reflect.KClass

/** Creates the ViewModels that the graph binds with [ViewModelKey]. */
@Inject
class ViewModelFactory(private val creators: Map<KClass<out ViewModel>, () -> ViewModel>) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(
        modelClass: KClass<T>,
        extras: CreationExtras,
    ): T {
        val creator = requireNotNull(creators[modelClass]) { "Unknown ViewModel $modelClass: bind it in ViewModelModule" }
        return creator() as T
    }
}
