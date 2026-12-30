package cat.xlagunas.viv.di

import androidx.lifecycle.ViewModelProvider
import app.cash.sqldelight.db.SqlDriver
import cat.xlagunas.call.CallDataModule
import cat.xlagunas.conference.di.IosConferenceDependencies
import cat.xlagunas.contact.di.ContactModule
import cat.xlagunas.core.message.AppMessages
import cat.xlagunas.core.navigation.Navigator
import cat.xlagunas.core.network.BaseUrl
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.core.persistence.KeyValueStore
import cat.xlagunas.core.persistence.db.UserDao
import cat.xlagunas.core.scheduler.CoroutineDispatchers
import cat.xlagunas.push.PushModule
import cat.xlagunas.user.UserModule
import cat.xlagunas.viv.notification.IosNotificationAccess
import cat.xlagunas.viv.social.NativeGoogle
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides

/** The application graph of iOS. It receives the [Navigator], so it does not know which UI runs. */
@DependencyGraph(
    AppScope::class,
    bindingContainers = [
        CommonModule::class,
        ViewModelModule::class,
        UserModule::class,
        ContactModule::class,
        PushModule::class,
        CallDataModule::class,
        IosAppModule::class,
    ],
)
interface IosAppGraph : IosConferenceDependencies {
    val viewModelFactory: ViewModelProvider.Factory
    val appMessages: AppMessages
    val authDataStore: AuthDataStore
    val keyValueStore: KeyValueStore
    val userDao: UserDao
    val dispatchers: CoroutineDispatchers

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(
            @Provides navigator: Navigator,
            @Provides notificationAccess: IosNotificationAccess,
            @Provides driver: SqlDriver,
            @Provides @BaseUrl baseUrl: String,
            /** Null in a build without a Google client. */
            @Provides nativeGoogle: NativeGoogle?,
        ): IosAppGraph
    }
}
