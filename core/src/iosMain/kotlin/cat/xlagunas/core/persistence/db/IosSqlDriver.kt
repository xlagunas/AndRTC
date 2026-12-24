package cat.xlagunas.core.persistence.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import cat.xlagunas.core.persistence.sql.VivDatabase
import co.touchlab.sqliter.DatabaseConfiguration

/** iOS driver with foreign keys enforced; a null [name] means an in-memory database. */
fun iosSqlDriver(name: String?): SqlDriver =
    NativeSqliteDriver(
        schema = VivDatabase.Schema,
        name = name ?: "in-memory",
        onConfiguration = { configuration ->
            configuration.copy(
                name = name,
                inMemory = name == null,
                extendedConfig = DatabaseConfiguration.Extended(foreignKeyConstraints = true),
            )
        },
    )
