package com.peekly.app.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.peekly.app.data.preferences.UserPreferencesRepository
import com.peekly.app.domain.model.Category
import com.peekly.app.domain.model.PlanItem
import com.peekly.app.domain.model.PlanItemType
import com.peekly.app.domain.model.Priority
import com.peekly.app.domain.repository.CategoryRepository
import com.peekly.app.domain.repository.PlanRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val userPreferencesRepository: UserPreferencesRepository,
    categoryRepository: CategoryRepository,
    private val planRepository: PlanRepository
) : ViewModel() {

    val categories: StateFlow<List<Category>> = categoryRepository.observeAll()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val _userName = MutableStateFlow("")
    val userName: StateFlow<String> = _userName.asStateFlow()

    private val _firstTaskTitle = MutableStateFlow("")
    val firstTaskTitle: StateFlow<String> = _firstTaskTitle.asStateFlow()

    private val _selectedCategoryId = MutableStateFlow<Long?>(null)
    val selectedCategoryId: StateFlow<Long?> = _selectedCategoryId.asStateFlow()

    fun updateUserName(value: String) {
        _userName.value = value
    }

    fun updateFirstTaskTitle(value: String) {
        _firstTaskTitle.value = value
    }

    fun selectCategory(categoryId: Long) {
        _selectedCategoryId.value = categoryId
    }

    fun syncFromPreferences() {
        viewModelScope.launch {
            _userName.value = userPreferencesRepository.preferences.first().userName
            _firstTaskTitle.value = ""
            _selectedCategoryId.value = null
        }
    }

    fun completeOnboarding(addFirstTask: Boolean) {
        viewModelScope.launch {
            val cleanedName = _userName.value.trim()
            if (cleanedName.isNotEmpty()) {
                userPreferencesRepository.setUserName(cleanedName)
            }
            val trimmed = _firstTaskTitle.value.trim()
            if (addFirstTask && trimmed.isNotEmpty()) {
                val categoryId = _selectedCategoryId.value
                    ?: categories.value.firstOrNull()?.id
                    ?: 1L
                planRepository.upsertItem(
                    PlanItem(
                        type = PlanItemType.TASK,
                        title = trimmed,
                        categoryId = categoryId,
                        priority = Priority.MEDIUM,
                        scheduledDate = LocalDate.now()
                    )
                )
            }
            userPreferencesRepository.setOnboardingCompleted(true)
        }
    }
}
