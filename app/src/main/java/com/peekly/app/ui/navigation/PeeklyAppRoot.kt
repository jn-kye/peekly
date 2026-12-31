package com.peekly.app.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.peekly.app.data.preferences.UserPreferences
import com.peekly.app.data.preferences.UserPreferencesRepository
import com.peekly.app.domain.model.Category
import com.peekly.app.domain.model.GoalWithProgress
import com.peekly.app.domain.model.PlanItem
import com.peekly.app.domain.model.Subtask
import com.peekly.app.domain.repository.CategoryRepository
import com.peekly.app.domain.repository.GoalRepository
import com.peekly.app.domain.repository.PlanRepository
import com.peekly.app.ui.backlog.BacklogScreen
import com.peekly.app.ui.dashboard.TodayScreen
import com.peekly.app.ui.designsystem.PeeklyBottomBar
import com.peekly.app.ui.designsystem.PeeklyFloatingActionPill
import com.peekly.app.ui.designsystem.PeeklyTab
import com.peekly.app.ui.designsystem.PeeklyTheme
import com.peekly.app.ui.editor.PlanItemEditorSheet
import com.peekly.app.ui.onboarding.OnboardingScreen
import com.peekly.app.ui.settings.SettingsScreen
import com.peekly.app.ui.voice.VoiceScheduleSheet
import com.peekly.app.ui.weekly.WeekScreen
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlin.math.sign

sealed interface DeepLinkAction {
    data object OpenQuickAdd : DeepLinkAction
    data object OpenVoice : DeepLinkAction
    data class OpenItem(val itemId: Long) : DeepLinkAction
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MainViewModel @Inject constructor(
    userPreferencesRepository: UserPreferencesRepository,
    categoryRepository: CategoryRepository,
    goalRepository: GoalRepository,
    private val planRepository: PlanRepository
) : ViewModel() {

    /** Nullable initial value prevents an onboarding flash on cold launch. */
    val userPreferences: StateFlow<UserPreferences?> = userPreferencesRepository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    val categories: StateFlow<List<Category>> = categoryRepository.observeAll()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val goals: StateFlow<List<GoalWithProgress>> = goalRepository.observeActiveWithProgress()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val editingItemId = MutableStateFlow<Long?>(null)

    val editingSubtasks: StateFlow<List<Subtask>> = editingItemId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else planRepository.observeSubtasks(id)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    fun setEditingItemId(id: Long?) {
        editingItemId.value = id
    }

    fun saveItem(item: PlanItem, onDone: () -> Unit) {
        viewModelScope.launch {
            planRepository.upsertItem(item)
            onDone()
        }
    }

    fun deleteItem(id: Long, onDone: () -> Unit) {
        viewModelScope.launch {
            planRepository.deleteItem(id)
            onDone()
        }
    }

    fun addSubtask(parentId: Long, title: String) {
        viewModelScope.launch {
            planRepository.upsertSubtask(
                Subtask(parentItemId = parentId, title = title)
            )
        }
    }

    fun toggleSubtask(id: Long, completed: Boolean) {
        viewModelScope.launch {
            planRepository.setSubtaskCompleted(id, completed)
        }
    }

    fun deleteSubtask(id: Long) {
        viewModelScope.launch {
            planRepository.deleteSubtask(id)
        }
    }

    fun loadItemById(id: Long, onLoaded: (PlanItem?) -> Unit) {
        viewModelScope.launch {
            val item = planRepository.observeById(id).first()
            onLoaded(item)
        }
    }
}

@Composable
fun PeeklyAppRoot(
    viewModel: MainViewModel = hiltViewModel(),
    deepLinkAction: DeepLinkAction? = null,
    onDeepLinkConsumed: () -> Unit = {}
) {
    val prefs by viewModel.userPreferences.collectAsStateWithLifecycle()

    if (prefs == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PeeklyTheme.colors.canvas)
        )
        return
    }

    val onboardingDone = prefs?.onboardingCompleted == true

    AnimatedContent(
        targetState = onboardingDone,
        transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(200)) },
        label = "root_onboarding_switch"
    ) { completed ->
        if (!completed) {
            OnboardingScreen()
        } else {
            PeeklyMainScaffold(
                viewModel = viewModel,
                deepLinkAction = deepLinkAction,
                onDeepLinkConsumed = onDeepLinkConsumed
            )
        }
    }
}

@Composable
private fun PeeklyMainScaffold(
    viewModel: MainViewModel,
    deepLinkAction: DeepLinkAction?,
    onDeepLinkConsumed: () -> Unit
) {
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val goals by viewModel.goals.collectAsStateWithLifecycle()
    val editingSubtasks by viewModel.editingSubtasks.collectAsStateWithLifecycle()

    val colors = PeeklyTheme.colors
    val density = LocalDensity.current
    val glideOffsetPx = remember(density) { with(density) { 14.dp.toPx() } }

    var currentTab by remember { mutableStateOf(PeeklyTab.TODAY) }
    var todaySelectedDate by remember { mutableStateOf(LocalDate.now()) }
    var visitedTabs by remember { mutableStateOf(setOf(PeeklyTab.TODAY)) }
    var showEditor by remember { mutableStateOf(false) }
    var showVoiceSheet by remember { mutableStateOf(false) }
    var editorItem by remember { mutableStateOf<PlanItem?>(null) }
    var editorDefaultDate by remember { mutableStateOf<LocalDate?>(LocalDate.now()) }
    var editorDefaultStartTime by remember { mutableStateOf<LocalTime?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Pre-warm remaining tabs quietly after Frame 1 so first tab tap has zero stutter
    LaunchedEffect(Unit) {
        delay(400L)
        visitedTabs = PeeklyTab.entries.toSet()
    }

    fun selectTab(tab: PeeklyTab) {
        if (tab !in visitedTabs) {
            visitedTabs = visitedTabs + tab
        }
        currentTab = tab
    }

    fun openNewItem(defaultDate: LocalDate?, defaultStartTime: LocalTime? = null) {
        editorItem = null
        editorDefaultDate = defaultDate
        editorDefaultStartTime = defaultStartTime
        viewModel.setEditingItemId(null)
        showEditor = true
    }

    fun openEditItem(item: PlanItem) {
        editorItem = item
        editorDefaultDate = item.scheduledDate
        editorDefaultStartTime = item.startTime
        viewModel.setEditingItemId(item.id)
        showEditor = true
    }

    LaunchedEffect(deepLinkAction) {
        when (deepLinkAction) {
            DeepLinkAction.OpenQuickAdd -> {
                openNewItem(LocalDate.now())
                onDeepLinkConsumed()
            }
            DeepLinkAction.OpenVoice -> {
                showVoiceSheet = true
                onDeepLinkConsumed()
            }
            is DeepLinkAction.OpenItem -> {
                viewModel.loadItemById(deepLinkAction.itemId) { loaded ->
                    if (loaded != null) openEditItem(loaded)
                }
                onDeepLinkConsumed()
            }
            null -> Unit
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = colors.canvas,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                PeeklyBottomBar(
                    currentTab = currentTab,
                    onSelectTab = ::selectTab
                )
            }
        ) { _ ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                PeeklyTab.entries.forEach { tab ->
                    if (tab in visitedTabs) {
                        val isSelected = tab == currentTab
                        val alpha by animateFloatAsState(
                            targetValue = if (isSelected) 1f else 0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = 520f
                            ),
                            label = "tab_alpha_${tab.name}"
                        )
                        val targetOffset = if (isSelected) {
                            0f
                        } else {
                            (tab.ordinal - currentTab.ordinal).sign * glideOffsetPx
                        }
                        val offsetPx by animateFloatAsState(
                            targetValue = targetOffset,
                            animationSpec = spring(
                                dampingRatio = 0.94f,
                                stiffness = 460f
                            ),
                            label = "tab_offset_${tab.name}"
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(if (isSelected) 1f else 0f)
                                .graphicsLayer {
                                    this.alpha = alpha
                                    translationX = offsetPx
                                }
                                .then(
                                    if (!isSelected) {
                                        Modifier
                                            .clearAndSetSemantics {}
                                            .pointerInput(Unit) {
                                                awaitPointerEventScope {
                                                    while (true) {
                                                        awaitPointerEvent(PointerEventPass.Initial)
                                                            .changes.forEach { it.consume() }
                                                    }
                                                }
                                            }
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            when (tab) {
                                PeeklyTab.TODAY -> TodayScreen(
                                    onEditItem = ::openEditItem,
                                    onQuickAddForDate = { date -> openNewItem(date) },
                                    onSelectedDateChange = { todaySelectedDate = it }
                                )
                                PeeklyTab.WEEK -> WeekScreen(
                                    onEditItem = ::openEditItem,
                                    onEmptySlotTap = { date, time -> openNewItem(date, time) },
                                    onShowMessage = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                )
                                PeeklyTab.BACKLOG -> BacklogScreen(
                                    onEditItem = ::openEditItem,
                                    onQuickAddBacklog = { openNewItem(null) }
                                )
                                PeeklyTab.SETTINGS -> SettingsScreen()
                            }
                        }
                    }
                }

                // Smooth spring reveal/hide for floating pill on Today & Backlog
                AnimatedVisibility(
                    visible = currentTab == PeeklyTab.TODAY || currentTab == PeeklyTab.BACKLOG,
                    enter = fadeIn(tween(180)) + scaleIn(
                        initialScale = 0.88f,
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f)
                    ),
                    exit = fadeOut(tween(130)) + scaleOut(targetScale = 0.88f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .zIndex(2f)
                        .navigationBarsPadding()
                        .padding(end = 20.dp, bottom = 78.dp)
                ) {
                    PeeklyFloatingActionPill(
                        onQuickAdd = {
                            openNewItem(
                                if (currentTab == PeeklyTab.BACKLOG) null else todaySelectedDate
                            )
                        },
                        onVoiceClick = {
                            showVoiceSheet = true
                        }
                    )
                }
            }
        }
    }

    if (showEditor) {
        PlanItemEditorSheet(
            initialItem = editorItem,
            defaultDate = editorDefaultDate,
            defaultStartTime = editorDefaultStartTime,
            categories = categories,
            goals = goals,
            subtasks = editingSubtasks,
            onSave = { item ->
                viewModel.saveItem(item) {
                    showEditor = false
                    viewModel.setEditingItemId(null)
                }
            },
            onDelete = { id ->
                viewModel.deleteItem(id) {
                    showEditor = false
                    viewModel.setEditingItemId(null)
                }
            },
            onAddSubtask = viewModel::addSubtask,
            onToggleSubtask = viewModel::toggleSubtask,
            onDeleteSubtask = viewModel::deleteSubtask,
            onDismiss = {
                showEditor = false
                viewModel.setEditingItemId(null)
            }
        )
    }

    if (showVoiceSheet) {
        VoiceScheduleSheet(
            onCommitted = { count ->
                showVoiceSheet = false
                scope.launch {
                    val msg = if (count == 1) "Added 1 item" else "Added $count items"
                    snackbarHostState.showSnackbar(msg)
                }
            },
            onDismiss = { showVoiceSheet = false }
        )
    }
}
