package cat.xlagunas.core.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import dev.zacsweers.metro.Inject
import kotlin.reflect.KClass

@Suppress("UNCHECKED_CAST")
@Inject
class ViewModelFactory(private val creators: Map<KClass<out ViewModel>, () -> ViewModel>) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        var creator: (() -> ViewModel)? = creators[modelClass.kotlin]
        if (creator == null) {
            for ((key, value) in creators) {
                if (modelClass.isAssignableFrom(key.java)) {
                    creator = value
                    break
                }
            }
        }
        if (creator == null) {
            throw IllegalArgumentException("unknown model class " + modelClass)
        }
        try {
            return creator() as T
        } catch (e: Exception) {
            throw RuntimeException(e)
        }
    }
}
