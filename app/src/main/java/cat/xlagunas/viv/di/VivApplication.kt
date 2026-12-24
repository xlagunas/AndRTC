package cat.xlagunas.viv.di

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModelProvider
import cat.xlagunas.conference.di.ConferenceDependencies
import cat.xlagunas.conference.di.HasConferenceDependencies
import cat.xlagunas.core.di.HasViewModelFactory
import cat.xlagunas.user.social.HasSocialSignIn
import cat.xlagunas.user.social.SocialSignInFactory
import cat.xlagunas.viv.BuildConfig
import cat.xlagunas.viv.logging.configureLogging
import dev.zacsweers.metro.createGraphFactory

open class VivApplication : Application(), HasViewModelFactory, HasConferenceDependencies, HasSocialSignIn {
    override fun factory(): ViewModelProvider.Factory {
        return appComponent.viewModelProvider()
    }

    override fun conferenceDependencies(): ConferenceDependencies = appComponent

    override fun socialSignInFactory(): SocialSignInFactory = appComponent.socialSignInFactory()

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
