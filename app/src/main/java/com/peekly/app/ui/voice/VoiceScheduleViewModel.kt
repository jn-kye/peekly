package com.peekly.app.ui.voice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.peekly.app.data.preferences.UserPreferencesRepository
import com.peekly.app.domain.model.Category
import com.peekly.app.domain.model.PlanItem
import com.peekly.app.domain.model.PlanItemType
import com.peekly.app.domain.model.Priority
import com.peekly.app.domain.repository.CategoryRepository
import com.peekly.app.domain.repository.PlanRepository
import com.peekly.app.domain.repository.VoiceSchedulingEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject

data class EditableVoiceItem(
    val localId: Int,
    val title: String,
    val categoryId: Long,
    val priority: Priority,
    val date: LocalDate?,
    val startTime: LocalTime?,
    val durationMinutes: Int?,
    val deadline: LocalDateTime?
)

data class VoiceSheetUiState(
    val inputText: String = "",
    val isProcessing: Boolean = false,
    val sourceLabel: String? = null,
    val errorMessage: String? = null,
    val hasGeminiKey: Boolean = false,
    val categories: List<Category> = emptyList(),
    val suggestions: List<EditableVoiceItem> = emptyList()
)

@HiltViewModel
class VoiceScheduleViewModel @Inject constructor(
    private val engine: VoiceSchedulingEngine,
    categoryRepository: CategoryRepository,
    private val planRepository: PlanRepository,
    prefsRepo: UserPreferencesRepository
) : ViewModel() {

    private val idGen = AtomicInteger(1)
    private val draftState = MutableStateFlow(VoiceSheetUiState())

    val uiState: StateFlow<VoiceSheetUiState> = combine(
        draftState,
        categoryRepository.observeAll(),
        prefsRepo.preferences
    ) { draft, categories, prefs ->
        draft.copy(
            categories = categories,
            hasGeminiKey = prefs.hasGeminiApiKey
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VoiceSheetUiState()
    )

    fun updateInput(text: String) {
        draftState.update { it.copy(inputText = text, errorMessage = null) }
    }

    fun showError(message: String) {
        draftState.update { it.copy(errorMessage = message) }
    }

    fun organize(transcriptOverride: String? = null) {
        val text = (transcriptOverride ?: draftState.value.inputText).trim()
        if (text.isEmpty()) return

        viewModelScope.launch {
            draftState.update {
                it.copy(inputText = text, isProcessing = true, errorMessage = null)
            }
            val cats = uiState.value.categories
            val result = engine.parseTranscript(text, cats, LocalDate.now())
            result.onSuccess { parsed ->
                val defaultCat = cats.firstOrNull()?.id ?: 1L
                val editable = parsed.map { s ->
                    EditableVoiceItem(
                        localId = idGen.getAndIncrement(),
                        title = s.title,
                        categoryId = s.suggestedCategoryId ?: defaultCat,
                        priority = s.suggestedPriority,
                        date = s.suggestedDate,
                        startTime = s.suggestedStartTime,
                        durationMinutes = s.suggestedDurationMinutes,
                        deadline = s.deadline
                    )
                }
                val source = parsed.firstOrNull()?.confidenceNotes
                draftState.update {
                    it.copy(
                        isProcessing = false,
                        suggestions = editable,
                        sourceLabel = source,
                        errorMessage = if (editable.isEmpty()) "Couldn’t detect a task yet" else null
                    )
                }
            }.onFailure {
                draftState.update {
                    it.copy(isProcessing = false, errorMessage = "Couldn’t organize right now")
                }
            }
        }
    }

    fun updateItem(localId: Int, transform: (EditableVoiceItem) -> EditableVoiceItem) {
        draftState.update { state ->
            state.copy(
                suggestions = state.suggestions.map { item ->
                    if (item.localId == localId) transform(item) else item
                }
            )
        }
    }

    fun removeItem(localId: Int) {
        draftState.update { state ->
            state.copy(suggestions = state.suggestions.filterNot { it.localId == localId })
        }
    }

    fun commitAll(onDone: (Int) -> Unit) {
        val toSave = draftState.value.suggestions.filter { it.title.isNotBlank() }
        if (toSave.isEmpty()) return

        viewModelScope.launch {
            toSave.forEach { item ->
                planRepository.upsertItem(
                    PlanItem(
                        type = PlanItemType.TASK,
                        title = item.title.trim(),
                        categoryId = item.categoryId,
                        priority = item.priority,
                        scheduledDate = item.date,
                        startTime = if (item.date != null) item.startTime else null,
                        durationMinutes = if (item.date != null && item.startTime != null) {
                            item.durationMinutes ?: 60
                        } else null,
                        deadline = item.deadline
                    )
                )
            }
            val count = toSave.size
            reset()
            onDone(count)
        }
    }

    fun reset() {
        draftState.value = VoiceSheetUiState()
    }
}
