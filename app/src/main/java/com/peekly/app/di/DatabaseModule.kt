package com.peekly.app.di

import android.content.Context
import androidx.room.Room
import com.peekly.app.data.local.PeeklyDatabase
import com.peekly.app.data.local.dao.CategoryDao
import com.peekly.app.data.local.dao.GoalDao
import com.peekly.app.data.local.dao.ItemOccurrenceDao
import com.peekly.app.data.local.dao.PlanItemDao
import com.peekly.app.data.local.dao.SubtaskDao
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
    fun providePeeklyDatabase(
        @ApplicationContext context: Context
    ): PeeklyDatabase = Room.databaseBuilder(
        context,
        PeeklyDatabase::class.java,
        PeeklyDatabase.DATABASE_NAME
    )
        .addCallback(PeeklyDatabase.seedCallback())
        .build()

    @Provides
    fun provideCategoryDao(database: PeeklyDatabase): CategoryDao = database.categoryDao()

    @Provides
    fun provideGoalDao(database: PeeklyDatabase): GoalDao = database.goalDao()

    @Provides
    fun providePlanItemDao(database: PeeklyDatabase): PlanItemDao = database.planItemDao()

    @Provides
    fun provideSubtaskDao(database: PeeklyDatabase): SubtaskDao = database.subtaskDao()

    @Provides
    fun provideItemOccurrenceDao(database: PeeklyDatabase): ItemOccurrenceDao =
        database.itemOccurrenceDao()
}
