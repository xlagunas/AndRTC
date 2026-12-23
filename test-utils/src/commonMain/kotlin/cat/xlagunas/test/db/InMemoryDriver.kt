package cat.xlagunas.test.db

import app.cash.sqldelight.db.SqlDriver

/** Driver over a new in-memory Viv database, with foreign keys enforced. Close it after the test. */
expect fun inMemoryDriver(): SqlDriver
