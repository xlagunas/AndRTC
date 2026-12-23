package cat.xlagunas.core.persistence.db

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import cat.xlagunas.core.persistence.sql.VivDatabase
import cat.xlagunas.core.scheduler.CoroutineDispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class FriendDao(
    private val database: VivDatabase,
    private val dispatchers: CoroutineDispatchers,
) {
    private val queries = database.friendQueries

    fun observeUserFriends(userId: Long): Flow<List<FriendEntity>> =
        queries.selectByUser(userId, ::FriendEntity).asFlow().mapToList(dispatchers.io)

    suspend fun findFriend(friendId: Long): FriendEntity? =
        withContext(dispatchers.io) { queries.selectById(friendId, ::FriendEntity).executeAsOneOrNull() }

    /** INSERT OR REPLACE: a friend with the same id overwrites the stored row. */
    suspend fun insert(friend: FriendEntity) {
        withContext(dispatchers.io) { insertOrReplace(friend) }
    }

    suspend fun insert(friends: List<FriendEntity>) {
        withContext(dispatchers.io) {
            database.transaction { friends.forEach(::insertOrReplace) }
        }
    }

    suspend fun delete(friend: FriendEntity) {
        withContext(dispatchers.io) { queries.deleteById(friend.friendId) }
    }

    /**
     * Replaces the friends of [userId] with [friends] in one transaction: observers see the old
     * list and then the new one, and a failure keeps the old rows.
     */
    suspend fun overrideContacts(
        userId: Long,
        friends: List<FriendEntity>,
    ) {
        withContext(dispatchers.io) {
            database.transaction {
                queries.deleteByUser(userId)
                friends.forEach(::insertOrReplace)
            }
        }
    }

    private fun insertOrReplace(friend: FriendEntity) {
        queries.insertOrReplace(
            friend.friendId,
            friend.userId,
            friend.username,
            friend.name,
            friend.email,
            friend.imageUrl,
            friend.relationShipStatus,
        )
    }
}
