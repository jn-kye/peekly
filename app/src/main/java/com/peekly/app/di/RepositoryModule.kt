package com.peekly.app.di

import com.peekly.app.data.calendar.CalendarProviderDataSource
import com.peekly.app.data.repository.CategoryRepositoryImpl
import com.peekly.app.data.repository.GoalRepositoryImpl
import com.peekly.app.data.repository.PlanRepositoryImpl
import com.peekly.app.domain.repository.CategoryRepository
import com.peekly.app.domain.repository.ExternalCalendarSource
import com.peekly.app.domain.repository.GoalRepository
import com.peekly.app.domain.repository.LlmClient
import com.peekly.app.domain.repository.PlanRepository
import com.peekly.app.domain.repository.VoiceSchedulingEngine
import com.peekly.app.voice.GeminiLlmClient
import com.peekly.app.voice.HybridVoiceSchedulingEngine
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindCategoryRepository(impl: CategoryRepositoryImpl): CategoryRepository

    @Binds
    @Singleton
    abstract fun bindGoalRepository(impl: GoalRepositoryImpl): GoalRepository

    @Binds
    @Singleton
    abstract fun bindPlanRepository(impl: PlanRepositoryImpl): PlanRepository

    @Binds
    @Singleton
    abstract fun bindExternalCalendarSource(impl: CalendarProviderDataSource): ExternalCalendarSource

    @Binds
    @Singleton
    abstract fun bindLlmClient(impl: GeminiLlmClient): LlmClient

    @Binds
    @Singleton
    abstract fun bindVoiceSchedulingEngine(impl: HybridVoiceSchedulingEngine): VoiceSchedulingEngine
}
