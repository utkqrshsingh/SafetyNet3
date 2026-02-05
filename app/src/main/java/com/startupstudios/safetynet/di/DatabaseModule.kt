package com.startupstudios.safetynet.di

import android.content.Context
import androidx.room.Room
import com.startupstudios.safetynet.data.local.db.dao.ContactDao
import com.startupstudios.safetynet.data.local.db.dao.SOSHistoryDao
import com.startupstudios.safetynet.data.local.db.dao.UserDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "safetynet_database"
        )
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    fun provideUserDao(database: AppDatabase): UserDao {
        return database.userDao()
    }

    @Provides
    fun provideContactDao(database: AppDatabase): ContactDao {
        return database.contactDao()
    }

    @Provides
    fun provideSOSHistoryDao(database: AppDatabase): SOSHistoryDao {
        return database.sosHistoryDao()
    }
}