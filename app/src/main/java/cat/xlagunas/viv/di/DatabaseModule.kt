package cat.xlagunas.viv.di

import android.content.Context
import app.cash.sqldelight.db.SqlDriver
import cat.xlagunas.core.persistence.db.androidSqlDriver
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

@BindingContainer
class DatabaseModule {
    @Provides
    @SingleIn(AppScope::class)
    fun provideSqlDriver(applicationContext: Context): SqlDriver = androidSqlDriver(applicationContext, "viv.db")
}
