package cat.xlagunas.viv.dagger

import android.annotation.TargetApi
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import cat.xlagunas.contact.data.FriendConverter
import cat.xlagunas.contact.data.SystemTimeProvider
import cat.xlagunas.contact.domain.TimeProvider
import cat.xlagunas.core.di.ApplicationScope
import cat.xlagunas.core.navigation.Navigator
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.core.push.ChannelId
import cat.xlagunas.core.scheduler.CoroutineDispatchers
import cat.xlagunas.user.UserConverter
import cat.xlagunas.user.auth.AuthPreferenceDataStore
import cat.xlagunas.viv.AndroidNavigator
import cat.xlagunas.viv.TopActivityProvider
import com.russhwolf.settings.Settings
import com.russhwolf.settings.SharedPreferencesSettings
import dagger.Module
import dagger.Provides
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
class ApplicationModule {
    @Provides
    fun provideAppContext(app: Application): Context = app

    @Provides
    fun provideSharedPreference(context: Context): SharedPreferences = context.getSharedPreferences("preferences", Context.MODE_PRIVATE)

    @Provides
    @Singleton
    fun provideSettings(context: Context): Settings =
        SharedPreferencesSettings(context.getSharedPreferences("preferences", Context.MODE_PRIVATE))

    @Provides
    fun provideCoroutineDispatchers() = CoroutineDispatchers(Dispatchers.IO, Dispatchers.Main, Dispatchers.Default)

    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides
    fun provideUserMapping() = UserConverter()

    @Provides
    fun provideFriendMapping() = FriendConverter()

    @Provides
    @Singleton
    fun provideAuthDataStore(settings: Settings): AuthDataStore = AuthPreferenceDataStore(settings)

    @Provides
    fun provideTimeProvider(): TimeProvider = SystemTimeProvider()

    @Provides
    fun provideNotificationManager(
        context: Context,
        @ChannelId channelId: String,
    ): NotificationManagerCompat {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            createNotificationChannel(context, channelId)
        }
        return NotificationManagerCompat.from(context)
    }

    @Provides
    @Singleton
    fun provideTopActivity(application: Application): TopActivityProvider {
        val topActivityProvider = TopActivityProvider()
        application.registerActivityLifecycleCallbacks(topActivityProvider)
        return topActivityProvider
    }

    @Provides
    @Singleton
    fun provideNavigator(topActivityProvider: TopActivityProvider): Navigator {
        return AndroidNavigator(topActivityProvider)
    }

    @TargetApi(26)
    private fun createNotificationChannel(
        context: Context,
        channelId: String,
    ) {
        val notificationManager =
            context.getSystemService(Service.NOTIFICATION_SERVICE) as NotificationManager
        val callNotificationChannel =
            NotificationChannel(
                channelId,
                "Call notifications",
                NotificationManager.IMPORTANCE_HIGH,
            )
        notificationManager.createNotificationChannel(callNotificationChannel)
    }
}
