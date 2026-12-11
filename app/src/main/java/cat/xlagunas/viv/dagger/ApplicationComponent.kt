package cat.xlagunas.viv.dagger

import android.app.Application
import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.ViewModelProvider
import app.cash.sqldelight.db.SqlDriver
import cat.xlagunas.call.CallComponent
import cat.xlagunas.call.CallDataModule
import cat.xlagunas.call.CallModule
import cat.xlagunas.call.CallRepository
import cat.xlagunas.contact.data.FriendConverter
import cat.xlagunas.contact.di.ContactModule
import cat.xlagunas.contact.domain.TimeProvider
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.core.persistence.db.FriendDao
import cat.xlagunas.core.persistence.db.UserDao
import cat.xlagunas.core.persistence.sql.VivDatabase
import cat.xlagunas.core.scheduler.CoroutineDispatchers
import cat.xlagunas.push.PushMessageRouter
import cat.xlagunas.push.PushModule
import cat.xlagunas.user.UserConverter
import cat.xlagunas.user.UserModule
import cat.xlagunas.viv.push.PushMessageHandler
import cat.xlagunas.viv.push.PushMessageProcessorsModule
import com.russhwolf.settings.Settings
import dagger.BindsInstance
import dagger.Component
import io.ktor.client.HttpClient
import okhttp3.OkHttpClient
import org.jetbrains.annotations.NotNull
import javax.inject.Singleton

@Component(
    modules = [
        ApplicationModule::class,
        NetworkModule::class,
        DatabaseModule::class,
        ViewModelModule::class,
        ContactModule::class,
        UserModule::class,
        PushModule::class,
        VariantModule::class,
        ContactModule::class,
        PushMessageProcessorsModule::class,
        CallDataModule::class,
    ],
)
@Singleton
interface ApplicationComponent {
    fun friendDao(): FriendDao

    fun userDao(): UserDao

    fun userConverter(): UserConverter

    fun coroutineDispatchers(): CoroutineDispatchers

    fun authTokenDataStore(): AuthDataStore

    fun vivDatabase(): VivDatabase

    fun sqlDriver(): SqlDriver

    fun settings(): Settings

    fun friendConverter(): FriendConverter

    fun okHttpClient(): OkHttpClient

    fun httpClient(): HttpClient

    fun context(): Context

    fun application(): Application

    fun timeProvider(): TimeProvider

    fun notificationManager(): NotificationManagerCompat

    fun viewModelProvider(): ViewModelProvider.Factory

    fun pushMessageRouter(): PushMessageRouter

    fun callRepository(): CallRepository

    @Component.Builder
    interface Builder {
        @BindsInstance
        fun withApplication(
            @NotNull app: Application,
        ): Builder

        fun build(): ApplicationComponent
    }

    fun callComponent(callModule: CallModule): CallComponent

    fun inject(pushMessageHandler: PushMessageHandler)
}
