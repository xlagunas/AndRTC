package cat.xlagunas.test.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import cat.xlagunas.core.persistence.sql.VivDatabase
import java.util.Properties

fun jdbcInMemoryDriver(): SqlDriver {
    val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties().apply { put("foreign_keys", "true") })
    VivDatabase.Schema.create(driver)
    return driver
}
