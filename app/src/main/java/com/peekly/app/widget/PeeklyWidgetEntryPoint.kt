package com.peekly.app.widget

import com.peekly.app.data.preferences.UserPreferencesRepository
import com.peekly.app.domain.repository.CategoryRepository
import com.peekly.app.domain.repository.ExternalCalendarSource
import com.peekly.app.domain.repository.PlanRepository
import com.peekly.app.notifications.AlarmScheduler
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface PeeklyWidgetEntryPoint {
    fun planRepository(): PlanRepository
    fun categoryRepository(): CategoryRepository
    fun userPreferencesRepository(): UserPreferencesRepository
    fun externalCalendarSource(): ExternalCalendarSource
    fun alarmScheduler(): AlarmScheduler
}
