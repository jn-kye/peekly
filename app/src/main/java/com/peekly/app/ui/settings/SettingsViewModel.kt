package com.peekly.app.ui.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.peekly.app.data.backup.PeeklyBackupManager
import com.peekly.app.data.preferences.ThemePreference
import com.peekly.app.data.preferences.UserPreferences
import com.peekly.app.data.preferences.UserPreferencesRepository
import com.peekly.app.domain.model.Category
import com.peekly.app.domain.repository.CategoryRepository
import com.peekly.app.domain.repository.DeviceCalendar
import com.peekly.app.domain.repository.ExternalCalendarSource
import com.peekly.app.notifications.AlarmScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val categories: List<Category> = emptyList(),
    val hasCalendarPermission: Boolean = false,
    val availableCalendars: List<DeviceCalendar> = emptyList(),
    val statusMessage: String? = null,
    val isDeletingAllData: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val userPreferencesRepository: UserPreferencesRepository,
    categoryRepository: CategoryRepository,
    private val externalCalendarSource: ExternalCalendarSource,
    private val alarmScheduler: AlarmScheduler,
    private val backupManager: PeeklyBackupManager
) : ViewModel() {

    private val hasCalendarPermission = MutableStateFlow(checkCalendarPermission())
    private val availableCalendars = MutableStateFlow<List<DeviceCalendar>>(emptyList())
    private val statusMessage = MutableStateFlow<String?>(null)
    private val isDeletingAllData = MutableStateFlow(false)

    val uiState: StateFlow<SettingsUiState> = combine(
        combine(
            userPreferencesRepository.preferences,
            categoryRepository.observeAll(),
            hasCalendarPermission,
            availableCalendars,
            statusMessage
        ) { prefs, categories, granted, calendars, message ->
            SettingsUiState(
                preferences = prefs,
                categories = categories,
                hasCalendarPermission = granted,
                availableCalendars = calendars,
                statusMessage = message
            )
        },
        isDeletingAllData
    ) { state, deleting ->
        state.copy(isDeletingAllData = deleting)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(hasCalendarPermission = checkCalendarPermission())
    )

    init {
        refreshCalendars()
    }

    private fun checkCalendarPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED

    fun refreshCalendars(enableIfEmptySelection: Boolean = false) {
        viewModelScope.launch {
            val granted = checkCalendarPermission()
            hasCalendarPermission.value = granted
            if (!granted) {
                availableCalendars.value = emptyList()
                return@launch
            }
            val list = externalCalendarSource.getAvailableCalendars()
            availableCalendars.value = list
            if (enableIfEmptySelection) {
                val currentPrefs = userPreferencesRepository.preferences.first()
                if (currentPrefs.selectedCalendarIds.isEmpty() && list.isNotEmpty()) {
                    userPreferencesRepository.setSelectedCalendarIds(list.map { it.id }.toSet())
                }
                userPreferencesRepository.setCalendarOverlayEnabled(true)
            }
        }
    }

    fun setCalendarOverlayEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setCalendarOverlayEnabled(enabled)
            if (enabled) {
                val granted = checkCalendarPermission()
                hasCalendarPermission.value = granted
                if (granted) {
                    val list = externalCalendarSource.getAvailableCalendars()
                    availableCalendars.value = list
                    val currentPrefs = userPreferencesRepository.preferences.first()
                    if (currentPrefs.selectedCalendarIds.isEmpty() && list.isNotEmpty()) {
                        userPreferencesRepository.setSelectedCalendarIds(list.map { it.id }.toSet())
                    }
                }
            }
        }
    }

    fun toggleCalendarId(calendarId: Long) {
        viewModelScope.launch {
            userPreferencesRepository.toggleCalendarId(calendarId)
        }
    }

    fun setDefaultReminderOffset(minutes: Int) {
        viewModelScope.launch {
            userPreferencesRepository.setDefaultReminderOffset(minutes)
            alarmScheduler.syncUpcomingReminders()
        }
    }

    fun setMorningBriefingEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setMorningBriefing(enabled)
            alarmScheduler.scheduleDailyBriefings(userPreferencesRepository.preferences.first())
        }
    }

    fun setEveningReviewEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setEveningReview(enabled)
            alarmScheduler.scheduleDailyBriefings(userPreferencesRepository.preferences.first())
        }
    }

    fun setLiveFocusNotificationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setLiveFocusNotificationEnabled(enabled)
            alarmScheduler.scheduleLiveFocusSync(userPreferencesRepository.preferences.first())
        }
    }

    fun setOpenGapSuggestionsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setOpenGapSuggestionsEnabled(enabled)
            alarmScheduler.scheduleOpenGapCheck(userPreferencesRepository.preferences.first())
        }
    }

    fun previewMorningBriefing() {
        alarmScheduler.triggerMorningBriefingPreview()
        statusMessage.value = "Morning briefing sent"
    }

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch {
            userPreferencesRepository.setThemePreference(theme)
        }
    }

    fun saveGeminiApiKey(key: String) {
        viewModelScope.launch {
            userPreferencesRepository.saveGeminiApiKey(key)
            statusMessage.value = if (key.isBlank()) "Switched to offline mode" else "Gemini key saved"
        }
    }

    fun clearGeminiApiKey() {
        viewModelScope.launch {
            userPreferencesRepository.clearGeminiApiKey()
            statusMessage.value = "Gemini key removed"
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            backupManager.exportToUri(uri)
                .onSuccess { count -> statusMessage.value = "Exported $count items" }
                .onFailure { statusMessage.value = "Export failed" }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            backupManager.importFromUri(uri)
                .onSuccess { count -> statusMessage.value = "Restored $count items" }
                .onFailure { statusMessage.value = "Import failed — invalid file" }
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    fun replayOnboarding() {
        viewModelScope.launch {
            userPreferencesRepository.setOnboardingCompleted(false)
        }
    }

    fun setUserName(name: String) {
        viewModelScope.launch {
            userPreferencesRepository.setUserName(name)
            statusMessage.value = if (name.isBlank()) "Greeting reset" else "Name updated"
        }
    }

    fun deleteAllData(onComplete: () -> Unit) {
        if (isDeletingAllData.value) return
        viewModelScope.launch {
            isDeletingAllData.value = true
            val result = backupManager.deleteAllData()
            isDeletingAllData.value = false
            result
                .onSuccess { onComplete() }
                .onFailure { statusMessage.value = "Could not delete data" }
        }
    }
}
