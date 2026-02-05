package com.startupstudios.safetynet.data.local.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sos_history")
data class SOSHistoryEntity(
    @PrimaryKey
    val id: String,
    val sosType: String,
    val latitude: Double,
    val longitude: Double,
    val address: String? = null,
    val status: String,
    val helpersCount: Int = 0,
    val createdAt: Long,
    val resolvedAt: Long? = null
)