package cat.xlagunas.viv.dagger

import android.content.Context
import app.cash.sqldelight.db.SqlDriver
import cat.xlagunas.core.persistence.db.FriendDao
import cat.xlagunas.core.persistence.db.UserDao
import cat.xlagunas.core.persistence.db.androidSqlDriver
import cat.xlagunas.core.persistence.db.createVivDatabase
import cat.xlagunas.core.persistence.sql.VivDatabase
import cat.xlagunas.core.scheduler.CoroutineDispatchers
import dagger.Module
import dagger.Provides
import javax.inject.Singleton

@Module
class DatabaseModule {
    @Provides
    @Singleton
    fun provideSqlDriver(applicationContext: Context): SqlDriver = androidSqlDriver(applicationContext, "viv.db")

    @Provides
    @Singleton
    internal fun provideDatabase(driver: SqlDriver): VivDatabase = createVivDatabase(driver)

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
}
