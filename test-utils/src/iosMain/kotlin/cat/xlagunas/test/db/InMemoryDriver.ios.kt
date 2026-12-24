package cat.xlagunas.test.db

import app.cash.sqldelight.db.SqlDriver
import cat.xlagunas.core.persistence.db.iosSqlDriver

actual fun inMemoryDriver(): SqlDriver = iosSqlDriver(null)
