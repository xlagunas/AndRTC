package cat.xlagunas.viv.di

import android.app.Application
import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.ViewModelProvider
import app.cash.sqldelight.db.SqlDriver
import cat.xlagunas.call.CallDataModule
import cat.xlagunas.conference.di.ConferenceDependencies
import cat.xlagunas.contact.data.FriendConverter
import cat.xlagunas.contact.di.ContactModule
import cat.xlagunas.contact.domain.TimeProvider
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.core.persistence.KeyValueStore
import cat.xlagunas.core.persistence.db.FriendDao
import cat.xlagunas.core.persistence.db.UserDao
import cat.xlagunas.core.persistence.sql.VivDatabase
import cat.xlagunas.push.PushMessageRouter
import cat.xlagunas.push.PushModule
import cat.xlagunas.user.UserConverter
import cat.xlagunas.user.UserModule
import cat.xlagunas.user.auth.AuthenticationRepository
import cat.xlagunas.user.social.SocialSignInFactory
import cat.xlagunas.viv.push.PushMessageHandler
import cat.xlagunas.viv.push.PushMessageProcessorsModule
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import io.ktor.client.HttpClient

@DependencyGraph(
    AppScope::class,
    bindingContainers = [
        ApplicationModule::class,
        CommonModule::class,
        NetworkModule::class,
        DatabaseModule::class,
        ViewModelModule::class,
        ContactModule::class,
        UserModule::class,
        PushModule::class,
        VariantModule::class,
        PushMessageProcessorsModule::class,
        CallDataModule::class,
    ],
)
interface ApplicationComponent : ConferenceDependencies {
    fun friendDao(): FriendDao

    fun userDao(): UserDao

    fun userConverter(): UserConverter

    fun authTokenDataStore(): AuthDataStore

    fun vivDatabase(): VivDatabase

    fun sqlDriver(): SqlDriver

    fun keyValueStore(): KeyValueStore

    fun friendConverter(): FriendConverter

    fun httpClient(): HttpClient

    fun context(): Context

    fun timeProvider(): TimeProvider

    fun notificationManager(): NotificationManagerCompat

    fun viewModelProvider(): ViewModelProvider.Factory

    fun pushMessageRouter(): PushMessageRouter

    fun socialSignInFactory(): SocialSignInFactory

    fun authenticationRepository(): AuthenticationRepository

    fun inject(pushMessageHandler: PushMessageHandler)

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(
            @Provides app: Application,
        ): ApplicationComponent
    }
}
