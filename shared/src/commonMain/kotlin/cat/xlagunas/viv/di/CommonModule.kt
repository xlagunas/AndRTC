package cat.xlagunas.viv.di

import app.cash.sqldelight.db.SqlDriver
import cat.xlagunas.contact.data.FriendConverter
import cat.xlagunas.contact.data.SystemTimeProvider
import cat.xlagunas.contact.domain.TimeProvider
import cat.xlagunas.core.di.ApplicationScope
import cat.xlagunas.core.persistence.AuthDataStore
import cat.xlagunas.core.persistence.KeyValueStore
import cat.xlagunas.core.persistence.db.FriendDao
import cat.xlagunas.core.persistence.db.UserDao
import cat.xlagunas.core.persistence.db.createVivDatabase
import cat.xlagunas.core.persistence.sql.VivDatabase
import cat.xlagunas.core.scheduler.CoroutineDispatchers
import cat.xlagunas.user.UserConverter
import cat.xlagunas.user.auth.AuthPreferenceDataStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * What the application graphs of Android and iOS provide in the same way. Each graph adds its own
 * SqlDriver, KeyValueStore, CoroutineDispatchers, HttpClient, Navigator and NotificationAccess.
 */
@BindingContainer
class CommonModule {
    @Provides
    @SingleIn(AppScope::class)
    fun provideDatabase(driver: SqlDriver): VivDatabase = createVivDatabase(driver)

    @Provides
    fun provideUserDao(
        database: VivDatabase,
        dispatchers: CoroutineDispatchers,
    ): UserDao = UserDao(database, dispatchers)

    @Provides
    fun provideFriendDao(
        database: VivDatabase,
        dispatchers: CoroutineDispatchers,
    ): FriendDao = FriendDao(database, dispatchers)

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
}
