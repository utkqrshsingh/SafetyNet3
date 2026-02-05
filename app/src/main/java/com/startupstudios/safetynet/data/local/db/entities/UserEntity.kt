package com.startupstudios.safetynet.data.local.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val phone: String,
    val email: String? = null,
    val profilePhotoUrl: String? = null,
    val isAadhaarVerified: Boolean = false,
    val isHelper: Boolean = false,
    val isHelperActive: Boolean = false,
    val trustScore: Float = 0f,
    val totalHelpsProvided: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)