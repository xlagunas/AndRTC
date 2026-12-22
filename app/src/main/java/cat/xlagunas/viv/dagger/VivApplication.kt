package cat.xlagunas.viv.dagger

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModelProvider
import cat.xlagunas.core.BuildConfig
import cat.xlagunas.core.di.HasViewModelFactory
import cat.xlagunas.viv.logging.configureLogging
import dev.zacsweers.metro.createGraphFactory

open class VivApplication : Application(), HasViewModelFactory {
    override fun factory(): ViewModelProvider.Factory {
        return appComponent.viewModelProvider()
    }

    val appComponent: ApplicationComponent by lazy {
        initApplicationComponent()
    }

    override fun onCreate() {
        super.onCreate()
        configureLogging(BuildConfig.DEBUG)
    }

    private fun initApplicationComponent(): ApplicationComponent {
        return createGraphFactory<ApplicationComponent.Factory>().create(this)
    }

    companion object {
        @JvmStatic
        fun appComponent(context: Context) = (context.applicationContext as VivApplication).appComponent
    }
}
