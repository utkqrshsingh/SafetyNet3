package com.startupstudios.safetynet.data.local.db.dao

import androidx.room.*
import com.startupstudios.safetynet.data.local.db.entities.UserEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {

    @Query("SELECT * FROM users WHERE id = :userId")
    fun getUserById(userId: String): Flow<UserEntity?>

    @Query("SELECT * FROM users LIMIT 1")
    fun getCurrentUser(): Flow<UserEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: UserEntity)

    @Update
    suspend fun updateUser(user: UserEntity)

    @Query("DELETE FROM users")
    suspend fun deleteAllUsers()

    @Query("UPDATE users SET isHelper = :isHelper, isHelperActive = :isActive WHERE id = :userId")
    suspend fun updateHelperStatus(userId: String, isHelper: Boolean, isActive: Boolean)

    @Query("UPDATE users SET isAadhaarVerified = :verified WHERE id = :userId")
    suspend fun updateAadhaarStatus(userId: String, verified: Boolean)
}