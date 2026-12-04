package cat.xlagunas.core.persistence.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class FriendDao {
    @Query("SELECT * FROM friend WHERE user_id = (:userId)")
    abstract fun observeUserFriends(userId: Long): Flow<List<FriendEntity>>

    @Query("SELECT * FROM friend WHERE user_id = (:userId) AND relationship_status = (:status)")
    abstract fun observeUserFriendsWithRelationship(
        userId: Long,
        status: String,
    ): Flow<List<FriendEntity>>

    @Query("SELECT * FROM friend WHERE user_id = (:userId) AND relationship_status NOT IN (:status)")
    abstract fun observeUserFriendsExceptRelationship(
        userId: Long,
        vararg status: String,
    ): Flow<List<FriendEntity>>

    @Query("SELECT * FROM friend WHERE name LIKE (:query) OR USERNAME LIKE (:query) OR email LIKE (:query)")
    abstract fun observeContactsMatching(query: String): Flow<List<FriendEntity>>

    @Query("UPDATE friend SET relationship_status = :status WHERE user_id = :userId AND id = :contactId")
    abstract fun update(
        userId: Long,
        contactId: Long,
        status: String,
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract fun insert(friendDbEntityList: List<FriendEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract fun insert(friendDbEntity: FriendEntity)

    @Delete
    abstract fun delete(friendDbEntity: FriendEntity)

    @Delete
    abstract fun delete(friendDbEntityList: List<FriendEntity>)

    @Query("DELETE FROM friend WHERE user_id = (:userId)")
    abstract fun deleteData(userId: Long)

    @Transaction
    open fun overrideContacts(
        userId: Long,
        friendDbEntityList: List<FriendEntity>,
    ) {
        deleteData(userId)
        insert(friendDbEntityList)
    }
}
