package com.peekly.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.peekly.app.data.security.SecureKeyStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.peeklyDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "peekly_prefs"
)

enum class ThemePreference {
    SYSTEM,
    LIGHT,
    DARK
}

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val userName: String = "",
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val calendarOverlayEnabled: Boolean = false,
    val selectedCalendarIds: Set<Long> = emptySet(),
    val defaultReminderOffsetMinutes: Int = 10,
    val morningBriefingEnabled: Boolean = true,
    val morningBriefingHour: Int = 8,
    val morningBriefingMinute: Int = 0,
    val eveningReviewEnabled: Boolean = false,
    val eveningReviewHour: Int = 20,
    val eveningReviewMinute: Int = 30,
    val liveFocusNotificationEnabled: Boolean = false,
    val openGapSuggestionsEnabled: Boolean = false,
    val hasGeminiApiKey: Boolean = false
)

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val secureKeyStore: SecureKeyStore
) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val USER_NAME = stringPreferencesKey("user_name")
        val THEME_PREFERENCE = stringPreferencesKey("theme_preference")
        val CALENDAR_OVERLAY_ENABLED = booleanPreferencesKey("calendar_overlay_enabled")
        val SELECTED_CALENDAR_IDS = stringSetPreferencesKey("selected_calendar_ids")
        val DEFAULT_REMINDER_OFFSET = intPreferencesKey("default_reminder_offset_minutes")
        val MORNING_BRIEFING_ENABLED = booleanPreferencesKey("morning_briefing_enabled")
        val MORNING_BRIEFING_HOUR = intPreferencesKey("morning_briefing_hour")
        val MORNING_BRIEFING_MINUTE = intPreferencesKey("morning_briefing_minute")
        val EVENING_REVIEW_ENABLED = booleanPreferencesKey("evening_review_enabled")
        val EVENING_REVIEW_HOUR = intPreferencesKey("evening_review_hour")
        val EVENING_REVIEW_MINUTE = intPreferencesKey("evening_review_minute")
        val LIVE_FOCUS_ENABLED = booleanPreferencesKey("live_focus_notification_enabled")
        val OPEN_GAP_ENABLED = booleanPreferencesKey("open_gap_suggestions_enabled")
        val ENCRYPTED_GEMINI_API_KEY = stringPreferencesKey("encrypted_gemini_api_key")
    }

    val preferences: Flow<UserPreferences> = context.peeklyDataStore.data.map { prefs ->
        val themeName = prefs[Keys.THEME_PREFERENCE]
        val theme = themeName
            ?.let { runCatching { ThemePreference.valueOf(it) }.getOrNull() }
            ?: ThemePreference.SYSTEM
        val selectedIds = prefs[Keys.SELECTED_CALENDAR_IDS]
            .orEmpty()
            .mapNotNull { it.toLongOrNull() }
            .toSet()

        UserPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            userName = prefs[Keys.USER_NAME].orEmpty(),
            themePreference = theme,
            calendarOverlayEnabled = prefs[Keys.CALENDAR_OVERLAY_ENABLED] ?: false,
            selectedCalendarIds = selectedIds,
            defaultReminderOffsetMinutes = prefs[Keys.DEFAULT_REMINDER_OFFSET] ?: 10,
            morningBriefingEnabled = prefs[Keys.MORNING_BRIEFING_ENABLED] ?: true,
            morningBriefingHour = prefs[Keys.MORNING_BRIEFING_HOUR] ?: 8,
            morningBriefingMinute = prefs[Keys.MORNING_BRIEFING_MINUTE] ?: 0,
            eveningReviewEnabled = prefs[Keys.EVENING_REVIEW_ENABLED] ?: false,
            eveningReviewHour = prefs[Keys.EVENING_REVIEW_HOUR] ?: 20,
            eveningReviewMinute = prefs[Keys.EVENING_REVIEW_MINUTE] ?: 30,
            liveFocusNotificationEnabled = prefs[Keys.LIVE_FOCUS_ENABLED] ?: false,
            openGapSuggestionsEnabled = prefs[Keys.OPEN_GAP_ENABLED] ?: false,
            hasGeminiApiKey = !prefs[Keys.ENCRYPTED_GEMINI_API_KEY].isNullOrBlank()
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.peeklyDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setUserName(name: String) {
        context.peeklyDataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = name.trim()
        }
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        context.peeklyDataStore.edit { prefs ->
            prefs[Keys.THEME_PREFERENCE] = theme.name
        }
    }

    suspend fun setCalendarOverlayEnabled(enabled: Boolean) {
        context.peeklyDataStore.edit { prefs ->
            prefs[Keys.CALENDAR_OVERLAY_ENABLED] = enabled
        }
    }

    suspend fun setSelectedCalendarIds(ids: Set<Long>) {
        context.peeklyDataStore.edit { prefs ->
            prefs[Keys.SELECTED_CALENDAR_IDS] = ids.map { it.toString() }.toSet()
        }
    }

    suspend fun toggleCalendarId(calendarId: Long) {
        context.peeklyDataStore.edit { prefs ->
            val current = prefs[Keys.SELECTED_CALENDAR_IDS].orEmpty().toMutableSet()
            val key = calendarId.toString()
            if (key in current) current.remove(key) else current.add(key)
            prefs[Keys.SELECTED_CALENDAR_IDS] = current
        }
    }

    suspend fun setDefaultReminderOffset(minutes: Int) {
        context.peeklyDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_REMINDER_OFFSET] = minutes.coerceAtLeast(0)
        }
    }

    suspend fun setMorningBriefing(enabled: Boolean, hour: Int = 8, minute: Int = 0) {
        context.peeklyDataStore.edit { prefs ->
            prefs[Keys.MORNING_BRIEFING_ENABLED] = enabled
            prefs[Keys.MORNING_BRIEFING_HOUR] = hour.coerceIn(0, 23)
            prefs[Keys.MORNING_BRIEFING_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setEveningReview(enabled: Boolean, hour: Int = 20, minute: Int = 30) {
        context.peeklyDataStore.edit { prefs ->
            prefs[Keys.EVENING_REVIEW_ENABLED] = enabled
            prefs[Keys.EVENING_REVIEW_HOUR] = hour.coerceIn(0, 23)
            prefs[Keys.EVENING_REVIEW_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setLiveFocusNotificationEnabled(enabled: Boolean) {
        context.peeklyDataStore.edit { prefs ->
            prefs[Keys.LIVE_FOCUS_ENABLED] = enabled
        }
    }

    suspend fun setOpenGapSuggestionsEnabled(enabled: Boolean) {
        context.peeklyDataStore.edit { prefs ->
            prefs[Keys.OPEN_GAP_ENABLED] = enabled
        }
    }

    suspend fun saveGeminiApiKey(rawKey: String) {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) {
            clearGeminiApiKey()
            return
        }
        val encrypted = secureKeyStore.encrypt(trimmed)
        context.peeklyDataStore.edit { prefs ->
            prefs[Keys.ENCRYPTED_GEMINI_API_KEY] = encrypted
        }
    }

    suspend fun clearGeminiApiKey() {
        context.peeklyDataStore.edit { prefs ->
            prefs.remove(Keys.ENCRYPTED_GEMINI_API_KEY)
        }
    }

    suspend fun getGeminiApiKey(): String? {
        val encrypted = context.peeklyDataStore.data.first()[Keys.ENCRYPTED_GEMINI_API_KEY]
            ?: return null
        if (encrypted.isBlank()) return null
        return secureKeyStore.decrypt(encrypted)
    }

    suspend fun clearAll() {
        context.peeklyDataStore.edit { it.clear() }
        secureKeyStore.deleteKey()
    }
}
