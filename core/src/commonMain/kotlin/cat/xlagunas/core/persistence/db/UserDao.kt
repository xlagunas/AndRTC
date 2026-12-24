package cat.xlagunas.core.persistence.db

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToOne
import app.cash.sqldelight.coroutines.mapToOneOrNull
import cat.xlagunas.core.persistence.sql.VivDatabase
import cat.xlagunas.core.scheduler.CoroutineDispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class UserDao(
    private val database: VivDatabase,
    private val dispatchers: CoroutineDispatchers,
) {
    private val queries = database.userQueries

    fun observeUserCount(): Flow<Int> = queries.countUsers().asFlow().mapToOne(dispatchers.io).map { it.toInt() }

    suspend fun findUser(): UserEntity? = withContext(dispatchers.io) { queries.selectFirst(::UserEntity).executeAsOneOrNull() }

    fun observeUser(): Flow<UserEntity?> = queries.selectFirst(::UserEntity).asFlow().mapToOneOrNull(dispatchers.io)

    suspend fun loadAllByUserId(vararg userIds: Long): List<UserEntity> =
        withContext(dispatchers.io) { queries.selectByIds(userIds.toList(), ::UserEntity).executeAsList() }

    /** Plain INSERT: fails if a user with the same id is already stored. */
    suspend fun insert(user: UserEntity) {
        withContext(dispatchers.io) {
            queries.insert(user.id, user.username, user.firstName, user.lastName, user.email, user.imageUrl)
        }
    }

    /** Stores [user], overwriting the row with the same id. */
    suspend fun replace(user: UserEntity) {
        withContext(dispatchers.io) {
            queries.replace(user.id, user.username, user.firstName, user.lastName, user.email, user.imageUrl)
        }
    }

    suspend fun deleteData() {
        withContext(dispatchers.io) { queries.deleteAll() }
    }

    /** Deletes every friend and then every user in one transaction (friends first because of the foreign key). */
    suspend fun clearAll() {
        withContext(dispatchers.io) {
            database.transaction {
                database.friendQueries.deleteAll()
                queries.deleteAll()
            }
        }
    }
}
