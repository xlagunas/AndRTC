package cat.xlagunas.test.db

import app.cash.sqldelight.db.SqlDriver

actual fun inMemoryDriver(): SqlDriver = jdbcInMemoryDriver()
