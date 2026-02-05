package com.startupstudios.safetynet.data.local.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "emergency_contacts")
data class ContactEntity(
    @PrimaryKey
    val id: String,
    val userId: String,
    val name: String,
    val phone: String,
    val relationship: String,
    val priority: Int = 1,
    val createdAt: Long = System.currentTimeMillis()
)