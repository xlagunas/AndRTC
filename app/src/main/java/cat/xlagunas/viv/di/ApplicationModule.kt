package cat.xlagunas.viv.di

import android.annotation.TargetApi
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import cat.xlagunas.contact.data.FriendConverter
import cat.xlagunas.contact.data.SystemTimeProvider
import cat.xlagunas.contact.domain.TimeProvider
import cat.xlagunas.core.di.ApplicationScope
import cat.xlagunas.core.navigation.Navigator
import cat.xlagunas.core.notification.NotificationAccess
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.core.persistence.KeyValueStore
import cat.xlagunas.core.persistence.SharedPreferencesKeyValueStore
import cat.xlagunas.core.push.ChannelId
import cat.xlagunas.core.scheduler.CoroutineDispatchers
import cat.xlagunas.user.UserConverter
import cat.xlagunas.user.auth.AuthPreferenceDataStore
import cat.xlagunas.viv.AndroidNavigator
import cat.xlagunas.viv.R
import cat.xlagunas.viv.TopActivityProvider
import cat.xlagunas.viv.notification.AndroidNotificationAccess
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

@BindingContainer
class ApplicationModule {
    @Provides
    fun provideAppContext(app: Application): Context = app

    @Provides
    @SingleIn(AppScope::class)
    fun provideKeyValueStore(context: Context): KeyValueStore =
        SharedPreferencesKeyValueStore(context.getSharedPreferences("preferences", Context.MODE_PRIVATE))

    @Provides
    fun provideCoroutineDispatchers(): CoroutineDispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.Main, Dispatchers.Default)

    @Provides
    @SingleIn(AppScope::class)
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides
    fun provideUserMapping(): UserConverter = UserConverter()

    @Provides
    fun provideFriendMapping(): FriendConverter = FriendConverter()

    @Provides
    @SingleIn(AppScope::class)
    fun provideAuthDataStore(settings: KeyValueStore): AuthDataStore = AuthPreferenceDataStore(settings)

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
    @SingleIn(AppScope::class)
    fun provideTopActivity(application: Application): TopActivityProvider {
        val topActivityProvider = TopActivityProvider()
        application.registerActivityLifecycleCallbacks(topActivityProvider)
        return topActivityProvider
    }

    @Provides
    @SingleIn(AppScope::class)
    fun provideNavigator(topActivityProvider: TopActivityProvider): Navigator {
        return AndroidNavigator(topActivityProvider)
    }

    @Provides
    fun provideNotificationAccess(
        context: Context,
        notificationManager: NotificationManagerCompat,
        @ChannelId channelId: String,
    ): NotificationAccess = AndroidNotificationAccess(context, notificationManager, channelId)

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
                context.getString(R.string.call_notification_channel_name),
                NotificationManager.IMPORTANCE_HIGH,
            )
        notificationManager.createNotificationChannel(callNotificationChannel)
    }
}
