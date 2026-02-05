package com.startupstudios.safetynet.data.local.db.dao

import androidx.room.*
import com.startupstudios.safetynet.data.local.db.entities.ContactEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactDao {

    @Query("SELECT * FROM emergency_contacts WHERE userId = :userId ORDER BY priority ASC")
    fun getContactsByUserId(userId: String): Flow<List<ContactEntity>>

    @Query("SELECT * FROM emergency_contacts ORDER BY priority ASC")
    fun getAllContacts(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM emergency_contacts WHERE id = :contactId")
    suspend fun getContactById(contactId: String): ContactEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContact(contact: ContactEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContacts(contacts: List<ContactEntity>)

    @Update
    suspend fun updateContact(contact: ContactEntity)

    @Delete
    suspend fun deleteContact(contact: ContactEntity)

    @Query("DELETE FROM emergency_contacts WHERE id = :contactId")
    suspend fun deleteContactById(contactId: String)

    @Query("DELETE FROM emergency_contacts WHERE userId = :userId")
    suspend fun deleteAllContactsByUserId(userId: String)

    @Query("SELECT COUNT(*) FROM emergency_contacts WHERE userId = :userId")
    suspend fun getContactCount(userId: String): Int

    @Query("SELECT MAX(priority) FROM emergency_contacts WHERE userId = :userId")
    suspend fun getMaxPriority(userId: String): Int?
}