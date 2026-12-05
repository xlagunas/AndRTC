package cat.xlagunas.core.persistence.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT COUNT(*) FROM user")
    fun observeUserCount(): Flow<Int>

    @Query("SELECT * FROM user LIMIT 1")
    suspend fun findUser(): UserEntity?

    @Query("SELECT * FROM user LIMIT 1")
    fun observeUser(): Flow<UserEntity?>

    @Query("SELECT * FROM user WHERE id IN (:userIds)")
    suspend fun loadAllByUserId(vararg userIds: Long): List<UserEntity>

    @Insert
    suspend fun insert(user: UserEntity)

    @Query("DELETE FROM user")
    suspend fun deleteData()
}
