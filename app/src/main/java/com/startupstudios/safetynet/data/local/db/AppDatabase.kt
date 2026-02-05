package com.startupstudios.safetynet.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.startupstudios.safetynet.data.local.db.dao.ContactDao
import com.startupstudios.safetynet.data.local.db.dao.SOSHistoryDao
import com.startupstudios.safetynet.data.local.db.dao.UserDao
import com.startupstudios.safetynet.data.local.db.entities.ContactEntity
import com.startupstudios.safetynet.data.local.db.entities.SOSHistoryEntity
import com.startupstudios.safetynet.data.local.db.entities.UserEntity

@Database(
    entities = [
        UserEntity::class,
        ContactEntity::class,
        SOSHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun contactDao(): ContactDao
    abstract fun sosHistoryDao(): SOSHistoryDao
}