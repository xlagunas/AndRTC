package cat.xlagunas.core.persistence.sql

import app.cash.sqldelight.db.SqlDriver
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.messageContains
import cat.xlagunas.test.db.jdbcInMemoryDriver
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

class VivDatabaseSchemaTest {
    private lateinit var driver: SqlDriver
    private lateinit var db: VivDatabase

    @BeforeTest
    fun setUp() {
        driver = jdbcInMemoryDriver()
        db = VivDatabase(driver)
    }

    @AfterTest
    fun tearDown() {
        driver.close()
    }

    @Test
    fun givenSchema_whenReadingVersion_thenIsOne() {
        assertThat(VivDatabase.Schema.version).isEqualTo(1L)
    }

    @Test
    fun givenNoUser_whenInsertingFriend_thenForeignKeyRejected() {
        assertFailure {
            db.friendQueries.insertOrReplace(10, 99, "bernat", "Bernat", "bernat@example.com", "", "ACCEPTED")
        }.messageContains("FOREIGN KEY")

        assertThat(db.friendQueries.selectByUser(99).executeAsList()).isEmpty()
    }

    @Test
    fun givenUserWithFriend_whenDeletingUsers_thenForeignKeyRejected() {
        db.userQueries.insert(1, "xavi", "Xavi", "Lagunas", "xavi@example.com", null)
        db.friendQueries.insertOrReplace(10, 1, "bernat", "Bernat", "bernat@example.com", "", "ACCEPTED")

        assertFailure { db.userQueries.deleteAll() }.messageContains("FOREIGN KEY")

        assertThat(db.userQueries.countUsers().executeAsOne()).isEqualTo(1L)
    }
}
