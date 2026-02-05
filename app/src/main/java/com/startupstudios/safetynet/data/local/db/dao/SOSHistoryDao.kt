package com.startupstudios.safetynet.data.local.db.dao

import androidx.room.*
import com.startupstudios.safetynet.data.local.db.entities.SOSHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SOSHistoryDao {

    @Query("SELECT * FROM sos_history ORDER BY createdAt DESC")
    fun getAllHistory(): Flow<List<SOSHistoryEntity>>

    @Query("SELECT * FROM sos_history ORDER BY createdAt DESC LIMIT :limit")
    fun getRecentHistory(limit: Int): Flow<List<SOSHistoryEntity>>

    @Query("SELECT * FROM sos_history WHERE id = :sosId")
    suspend fun getSOSById(sosId: String): SOSHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSOS(sos: SOSHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllSOS(sosList: List<SOSHistoryEntity>)

    @Update
    suspend fun updateSOS(sos: SOSHistoryEntity)

    @Query("DELETE FROM sos_history WHERE id = :sosId")
    suspend fun deleteSOSById(sosId: String)

    @Query("DELETE FROM sos_history")
    suspend fun deleteAllHistory()
}