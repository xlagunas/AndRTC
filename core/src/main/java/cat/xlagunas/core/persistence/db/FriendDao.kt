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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insert(friends: List<FriendEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insert(friend: FriendEntity)

    @Delete
    abstract suspend fun delete(friend: FriendEntity)

    @Query("DELETE FROM friend WHERE user_id = (:userId)")
    abstract suspend fun deleteData(userId: Long)

    @Transaction
    open suspend fun overrideContacts(
        userId: Long,
        friends: List<FriendEntity>,
    ) {
        deleteData(userId)
        insert(friends)
    }
}
