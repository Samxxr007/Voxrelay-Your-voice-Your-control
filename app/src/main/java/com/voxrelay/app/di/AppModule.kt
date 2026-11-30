package com.voxrelay.app.di

import android.content.Context
import androidx.room.Room
import com.voxrelay.app.data.local.ActivityDao
import com.voxrelay.app.data.local.ActivityDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideActivityDatabase(@ApplicationContext context: Context): ActivityDatabase {
        return Room.databaseBuilder(
            context,
            ActivityDatabase::class.java,
            "voxrelay_activity.db"
        ).build()
    }

    @Provides
    @Singleton
    fun provideActivityDao(database: ActivityDatabase): ActivityDao {
        return database.activityDao()
    }
}
