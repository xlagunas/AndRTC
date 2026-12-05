package cat.xlagunas.core.persistence.db

import app.cash.sqldelight.db.SqlDriver
import cat.xlagunas.core.persistence.sql.VivDatabase

fun createVivDatabase(driver: SqlDriver): VivDatabase = VivDatabase(driver)
