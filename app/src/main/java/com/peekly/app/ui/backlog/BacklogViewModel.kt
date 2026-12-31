package com.peekly.app.ui.backlog

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.peekly.app.domain.model.Category
import com.peekly.app.domain.model.Goal
import com.peekly.app.domain.model.GoalWithProgress
import com.peekly.app.domain.model.PlanItem
import com.peekly.app.domain.repository.CategoryRepository
import com.peekly.app.domain.repository.GoalRepository
import com.peekly.app.domain.repository.PlanRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class BacklogUiState(
    val isLoading: Boolean = true,
    val categories: List<Category> = emptyList(),
    val categoriesById: Map<Long, Category> = emptyMap(),
    val selectedCategoryId: Long? = null,
    val backlogItems: List<PlanItem> = emptyList(),
    val goals: List<GoalWithProgress> = emptyList()
)

@HiltViewModel
class BacklogViewModel @Inject constructor(
    private val planRepository: PlanRepository,
    categoryRepository: CategoryRepository,
    private val goalRepository: GoalRepository
) : ViewModel() {

    private val selectedCategoryId = MutableStateFlow<Long?>(null)

    val uiState: StateFlow<BacklogUiState> = combine(
        planRepository.observeBacklog(),
        categoryRepository.observeAll(),
        goalRepository.observeActiveWithProgress(),
        selectedCategoryId
    ) { items, categories, goals, selectedCat ->
        val filtered = if (selectedCat == null) items else items.filter { it.categoryId == selectedCat }
        BacklogUiState(
            isLoading = false,
            categories = categories,
            categoriesById = categories.associateBy { it.id },
            selectedCategoryId = selectedCat,
            backlogItems = filtered,
            goals = goals
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BacklogUiState(isLoading = true)
    )

    fun selectCategory(categoryId: Long?) {
        selectedCategoryId.value = categoryId
    }

    fun toggleTaskComplete(item: PlanItem) {
        viewModelScope.launch {
            planRepository.setItemCompleted(item.id, !item.isCompleted)
        }
    }

    fun saveGoal(goal: Goal) {
        viewModelScope.launch {
            goalRepository.upsert(goal)
        }
    }

    fun deleteGoal(goal: Goal) {
        viewModelScope.launch {
            goalRepository.delete(goal)
        }
    }
}
