package com.peekly.app.ui.backlog

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.peekly.app.domain.model.Category
import com.peekly.app.domain.model.Goal
import com.peekly.app.domain.model.PlanItem
import com.peekly.app.ui.designsystem.PeeklyCheckbox
import com.peekly.app.ui.designsystem.PeeklyEmptyState
import com.peekly.app.ui.designsystem.PeeklyHairlineDivider
import com.peekly.app.ui.designsystem.PeeklyInsetCard
import com.peekly.app.ui.designsystem.PeeklyTheme
import com.peekly.app.ui.designsystem.PeeklyType
import com.peekly.app.ui.designsystem.categoryBlockPalette
import com.peekly.app.ui.designsystem.tabular
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

@Composable
fun BacklogScreen(
    onEditItem: (PlanItem) -> Unit,
    onQuickAddBacklog: () -> Unit,
    viewModel: BacklogViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PeeklyTheme.colors
    var editingGoal by remember { mutableStateOf<Goal?>(null) }
    var showGoalSheet by remember { mutableStateOf(false) }

    val today = remember { LocalDate.now() }
    val dayShortFormatter = remember { DateTimeFormatter.ofPattern("EEE") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 20.dp,
            bottom = 140.dp
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Text(
                text = "Backlog",
                style = PeeklyType.largeTitle,
                color = colors.labelPrimary,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }

        // Category filter chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChipPill(
                    label = "All",
                    selected = uiState.selectedCategoryId == null,
                    onClick = { viewModel.selectCategory(null) }
                )
                uiState.categories.forEach { cat ->
                    FilterChipPill(
                        label = cat.name.substringBefore(" /"),
                        selected = uiState.selectedCategoryId == cat.id,
                        onClick = { viewModel.selectCategory(cat.id) }
                    )
                }
            }
        }

        // Unscheduled inbox list
        if (uiState.backlogItems.isNotEmpty()) {
            item {
                PeeklyInsetCard {
                    uiState.backlogItems.forEachIndexed { index, item ->
                        val catColor = uiState.categoriesById[item.categoryId]?.colorArgb ?: 0xFF8E8E93L
                        val palette = categoryBlockPalette(catColor, colors.isDark)
                        val deadline = item.deadline?.toLocalDate()
                        val isUrgent = deadline != null && ChronoUnit.DAYS.between(today, deadline) <= 2

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onEditItem(item) }
                                .padding(start = 16.dp, end = if (deadline != null) 14.dp else 6.dp, top = 4.dp, bottom = 4.dp)
                                .height(52.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(palette.dot)
                            )
                            Text(
                                text = item.title,
                                style = PeeklyType.subheadline,
                                color = colors.labelPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (deadline != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            if (isUrgent) colors.semanticRedContainer else colors.semanticOrangeContainer
                                        )
                                        .padding(horizontal = 9.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = deadline.format(dayShortFormatter),
                                        style = PeeklyType.caption.tabular().copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isUrgent) colors.semanticRedText else colors.semanticOrangeText
                                    )
                                }
                            } else {
                                PeeklyCheckbox(
                                    checked = item.isCompleted,
                                    onToggle = { viewModel.toggleTaskComplete(item) },
                                    borderColor = colors.labelTertiary.copy(alpha = 0.35f),
                                    checkedColor = palette.dot,
                                    contentDescriptionLabel = "Complete ${item.title}"
                                )
                            }
                        }
                        if (index < uiState.backlogItems.lastIndex) {
                            PeeklyHairlineDivider(modifier = Modifier.padding(start = 37.dp))
                        }
                    }
                }
            }
        } else if (!uiState.isLoading) {
            item {
                PeeklyEmptyState(
                    title = "Inbox is clear.",
                    subtitle = "Park unscheduled ideas here whenever they pop up.",
                    actionLabel = "Capture idea",
                    onAction = onQuickAddBacklog
                )
            }
        }

        // Goals heading (title case, clean + button)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Goals",
                    style = PeeklyType.title3,
                    color = colors.labelPrimary
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(colors.accentBlueContainer)
                        .clickable {
                            editingGoal = null
                            showGoalSheet = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add goal",
                        tint = colors.accentBlueOnContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (uiState.goals.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    uiState.goals.forEach { gwp ->
                        val catColor = uiState.categoriesById[gwp.goal.categoryId]?.colorArgb ?: 0xFF34C759L
                        val palette = categoryBlockPalette(catColor, colors.isDark)
                        val animatedProgress by animateFloatAsState(
                            targetValue = gwp.progress,
                            animationSpec = spring(),
                            label = "goal_progress"
                        )
                        PeeklyInsetCard(
                            modifier = Modifier.clickable {
                                editingGoal = gwp.goal
                                showGoalSheet = true
                            }
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = gwp.goal.title,
                                        style = PeeklyType.subheadline.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.labelPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${gwp.completedTasks}/${gwp.totalTasks}",
                                        style = PeeklyType.footnote.tabular(),
                                        color = colors.labelSecondary
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(colors.canvas)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(palette.dot)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showGoalSheet) {
        GoalEditorSheet(
            initialGoal = editingGoal,
            categories = uiState.categories,
            onSave = { goal ->
                viewModel.saveGoal(goal)
                showGoalSheet = false
            },
            onDelete = { goal ->
                viewModel.deleteGoal(goal)
                showGoalSheet = false
            },
            onDismiss = { showGoalSheet = false }
        )
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = PeeklyTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) colors.accentBlue else colors.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = PeeklyType.footnote,
            color = if (selected) {
                if (colors.isDark) Color(0xFF00244D) else Color.White
            } else {
                colors.labelSecondary
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GoalEditorSheet(
    initialGoal: Goal?,
    categories: List<Category>,
    onSave: (Goal) -> Unit,
    onDelete: (Goal) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = PeeklyTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(initialGoal) { mutableStateOf(initialGoal?.title.orEmpty()) }
    var categoryId by remember(initialGoal, categories) {
        mutableStateOf(initialGoal?.categoryId ?: categories.firstOrNull()?.id ?: 1L)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .imePadding()
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (initialGoal == null) "New goal" else "Edit goal",
                    style = PeeklyType.title3,
                    color = colors.labelPrimary
                )
                if (initialGoal != null) {
                    IconButton(onClick = { onDelete(initialGoal) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete goal", tint = colors.semanticRed)
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { Text("Goal title", style = PeeklyType.body, color = colors.labelSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accentBlue,
                    unfocusedBorderColor = colors.separator
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { cat ->
                    val selected = cat.id == categoryId
                    val palette = categoryBlockPalette(cat.colorArgb, colors.isDark)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) palette.container else colors.surfaceSecondary)
                            .border(
                                if (selected) 1.dp else 0.dp,
                                if (selected) palette.dot.copy(alpha = 0.55f) else Color.Transparent,
                                RoundedCornerShape(999.dp)
                            )
                            .clickable { categoryId = cat.id }
                            .padding(horizontal = 13.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(palette.dot)
                        )
                        Text(
                            text = cat.name.substringBefore(" /"),
                            style = PeeklyType.footnote,
                            color = if (selected) palette.title else colors.labelPrimary
                        )
                    }
                }
            }

            Button(
                onClick = {
                    val trimmed = title.trim()
                    if (trimmed.isEmpty()) return@Button
                    val goal = (initialGoal ?: Goal(title = trimmed, categoryId = categoryId)).copy(
                        title = trimmed,
                        categoryId = categoryId
                    )
                    onSave(goal)
                },
                enabled = title.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accentBlue,
                    contentColor = if (colors.isDark) Color(0xFF00244D) else Color.White
                )
            ) {
                Text("Save", style = PeeklyType.headline)
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
