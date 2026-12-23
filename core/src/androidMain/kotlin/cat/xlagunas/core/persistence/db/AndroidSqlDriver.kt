package cat.xlagunas.core.persistence.db

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import cat.xlagunas.core.persistence.sql.VivDatabase

/** Android driver with foreign keys enforced; a null [name] means an in-memory database. */
fun androidSqlDriver(
    context: Context,
    name: String?,
): SqlDriver =
    AndroidSqliteDriver(
        schema = VivDatabase.Schema,
        context = context,
        name = name,
        callback =
            object : AndroidSqliteDriver.Callback(VivDatabase.Schema) {
                override fun onConfigure(db: SupportSQLiteDatabase) {
                    super.onConfigure(db)
                    db.setForeignKeyConstraintsEnabled(true)
                }
            },
    )
