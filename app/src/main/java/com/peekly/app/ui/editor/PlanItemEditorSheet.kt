package com.peekly.app.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.unit.dp
import com.peekly.app.domain.model.Category
import com.peekly.app.domain.model.GoalWithProgress
import com.peekly.app.domain.model.PlanItem
import com.peekly.app.domain.model.PlanItemType
import com.peekly.app.domain.model.Priority
import com.peekly.app.domain.model.RecurrenceFrequency
import com.peekly.app.domain.model.RecurrenceRule
import com.peekly.app.domain.model.Subtask
import com.peekly.app.ui.designsystem.PeeklyCheckbox
import com.peekly.app.ui.designsystem.PeeklyHairlineDivider
import com.peekly.app.ui.designsystem.PeeklyTheme
import com.peekly.app.ui.designsystem.PeeklyType
import com.peekly.app.ui.designsystem.categoryBlockPalette
import com.peekly.app.ui.designsystem.tabular
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanItemEditorSheet(
    initialItem: PlanItem?,
    defaultDate: LocalDate?,
    defaultStartTime: LocalTime? = null,
    categories: List<Category>,
    goals: List<GoalWithProgress>,
    subtasks: List<Subtask>,
    onSave: (PlanItem) -> Unit,
    onDelete: (Long) -> Unit,
    onAddSubtask: (parentId: Long, title: String) -> Unit,
    onToggleSubtask: (subtaskId: Long, completed: Boolean) -> Unit,
    onDeleteSubtask: (subtaskId: Long) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = PeeklyTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val today = remember { LocalDate.now() }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d") }

    var type by remember(initialItem) { mutableStateOf(initialItem?.type ?: PlanItemType.TASK) }
    var title by remember(initialItem) { mutableStateOf(initialItem?.title.orEmpty()) }
    var notes by remember(initialItem) { mutableStateOf(initialItem?.notes.orEmpty()) }
    var categoryId by remember(initialItem, categories) {
        mutableStateOf(initialItem?.categoryId ?: categories.firstOrNull()?.id ?: 1L)
    }
    var goalId by remember(initialItem) { mutableStateOf(initialItem?.goalId) }
    var priority by remember(initialItem) { mutableStateOf(initialItem?.priority ?: Priority.MEDIUM) }
    var scheduledDate by remember(initialItem, defaultDate) {
        mutableStateOf(if (initialItem != null) initialItem.scheduledDate else defaultDate)
    }
    var hasTimeBlock by remember(initialItem, defaultStartTime) {
        mutableStateOf(if (initialItem != null) initialItem.startTime != null else defaultStartTime != null)
    }
    var startTime by remember(initialItem, defaultStartTime) {
        mutableStateOf(initialItem?.startTime ?: defaultStartTime ?: LocalTime.of(9, 0))
    }
    var durationMinutes by remember(initialItem) { mutableStateOf(initialItem?.durationMinutes ?: 60) }
    var recurrenceFreq by remember(initialItem) {
        mutableStateOf(initialItem?.recurrenceRule?.frequency)
    }
    var newSubtaskTitle by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .imePadding()
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (initialItem == null) "New item" else "Edit item",
                    style = PeeklyType.title3,
                    color = colors.labelPrimary
                )
                if (initialItem != null) {
                    IconButton(onClick = { onDelete(initialItem.id) }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete item",
                            tint = colors.semanticRed
                        )
                    }
                }
            }

            // Task / Event segmented control
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.canvas)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PlanItemType.entries.forEach { option ->
                    val selected = type == option
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) colors.surface else Color.Transparent)
                            .clickable { type = option }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (option == PlanItemType.TASK) "Task" else "Event",
                            style = PeeklyType.footnote,
                            color = if (selected) colors.labelPrimary else colors.labelSecondary
                        )
                    }
                }
            }

            // Title & Notes
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { Text("Title", style = PeeklyType.body, color = colors.labelSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accentBlue,
                    unfocusedBorderColor = colors.separator,
                    focusedTextColor = colors.labelPrimary,
                    unfocusedTextColor = colors.labelPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                placeholder = { Text("Notes (optional)", style = PeeklyType.subheadline, color = colors.labelSecondary) },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accentBlue,
                    unfocusedBorderColor = colors.separator,
                    focusedTextColor = colors.labelPrimary,
                    unfocusedTextColor = colors.labelPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Category chips
            EditorLabel("Life area")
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
                                width = if (selected) 1.dp else 0.dp,
                                color = if (selected) palette.dot.copy(alpha = 0.55f) else Color.Transparent,
                                shape = RoundedCornerShape(999.dp)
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

            // When (Schedule)
            EditorLabel("When")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EditorPill(
                    label = "Backlog",
                    selected = scheduledDate == null,
                    onClick = {
                        scheduledDate = null
                        hasTimeBlock = false
                    }
                )
                EditorPill(
                    label = "Today",
                    selected = scheduledDate == today,
                    onClick = { scheduledDate = today }
                )
                EditorPill(
                    label = "Tomorrow",
                    selected = scheduledDate == today.plusDays(1),
                    onClick = { scheduledDate = today.plusDays(1) }
                )
                val isCustomDate = scheduledDate != null &&
                    scheduledDate != today &&
                    scheduledDate != today.plusDays(1)
                EditorPill(
                    label = if (isCustomDate) {
                        scheduledDate!!.format(dateFormatter)
                    } else {
                        "Pick date"
                    },
                    selected = isCustomDate,
                    onClick = { showDatePicker = true }
                )
            }

            // Time-block toggle & pickers
            if (scheduledDate != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Time block", style = PeeklyType.subheadline, color = colors.labelPrimary)
                    Switch(
                        checked = hasTimeBlock,
                        onCheckedChange = { hasTimeBlock = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = colors.accentBlue
                        )
                    )
                }

                if (hasTimeBlock) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = startTime.format(timeFormatter),
                            style = PeeklyType.title3.tabular(),
                            color = colors.labelPrimary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(colors.surfaceSecondary)
                                    .clickable { startTime = startTime.minusMinutes(30) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "30m earlier", tint = colors.labelPrimary, modifier = Modifier.size(18.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(colors.surfaceSecondary)
                                    .clickable { startTime = startTime.plusMinutes(30) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "30m later", tint = colors.labelPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(9, 11, 14, 16, 18).forEach { hour ->
                            val t = LocalTime.of(hour, 0)
                            EditorPill(
                                label = t.format(timeFormatter),
                                selected = startTime == t,
                                onClick = { startTime = t }
                            )
                        }
                    }

                    EditorLabel("Duration")
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(30 to "30m", 60 to "1h", 90 to "1.5h", 120 to "2h").forEach { (mins, lbl) ->
                            EditorPill(
                                label = lbl,
                                selected = durationMinutes == mins,
                                onClick = { durationMinutes = mins }
                            )
                        }
                    }
                }
            }

            // Priority
            EditorLabel("Priority")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Priority.entries.forEach { p ->
                    EditorPill(
                        label = p.name.lowercase().replaceFirstChar { it.uppercase() },
                        selected = priority == p,
                        onClick = { priority = p }
                    )
                }
            }

            // Repeat
            if (scheduledDate != null) {
                EditorLabel("Repeat")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EditorPill(
                        label = "None",
                        selected = recurrenceFreq == null,
                        onClick = { recurrenceFreq = null }
                    )
                    listOf(
                        RecurrenceFrequency.DAILY to "Daily",
                        RecurrenceFrequency.WEEKLY to "Weekly",
                        RecurrenceFrequency.BIWEEKLY to "Biweekly",
                        RecurrenceFrequency.MONTHLY to "Monthly"
                    ).forEach { (freq, lbl) ->
                        EditorPill(
                            label = lbl,
                            selected = recurrenceFreq == freq,
                            onClick = { recurrenceFreq = freq }
                        )
                    }
                }
            }

            // Optional Goal link
            if (type == PlanItemType.TASK && goals.isNotEmpty()) {
                EditorLabel("Goal")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EditorPill(
                        label = "None",
                        selected = goalId == null,
                        onClick = { goalId = null }
                    )
                    goals.forEach { gwp ->
                        EditorPill(
                            label = gwp.goal.title,
                            selected = goalId == gwp.goal.id,
                            onClick = { goalId = gwp.goal.id }
                        )
                    }
                }
            }

            // Subtasks (when editing existing task)
            if (initialItem != null && type == PlanItemType.TASK) {
                PeeklyHairlineDivider()
                EditorLabel("Subtasks")
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    subtasks.forEach { subtask ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PeeklyCheckbox(
                                checked = subtask.isCompleted,
                                onToggle = { onToggleSubtask(subtask.id, !subtask.isCompleted) },
                                borderColor = colors.labelTertiary.copy(alpha = 0.4f),
                                contentDescriptionLabel = "Toggle subtask ${subtask.title}"
                            )
                            Text(
                                text = subtask.title,
                                style = PeeklyType.subheadline,
                                color = if (subtask.isCompleted) colors.labelSecondary else colors.labelPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onDeleteSubtask(subtask.id) }) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Delete subtask",
                                    tint = colors.labelSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newSubtaskTitle,
                            onValueChange = { newSubtaskTitle = it },
                            placeholder = { Text("Add subtask", style = PeeklyType.subheadline, color = colors.labelSecondary) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colors.accentBlue,
                                unfocusedBorderColor = colors.separator
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                val t = newSubtaskTitle.trim()
                                if (t.isNotEmpty()) {
                                    onAddSubtask(initialItem.id, t)
                                    newSubtaskTitle = ""
                                }
                            }
                        ) {
                            Text("Add", style = PeeklyType.footnote, color = colors.accentBlue)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Primary Save button
            Button(
                onClick = {
                    val trimmedTitle = title.trim()
                    if (trimmedTitle.isEmpty()) return@Button
                    val savedRule = recurrenceFreq?.let { freq ->
                        RecurrenceRule(frequency = freq)
                    }
                    val item = (initialItem ?: PlanItem(title = trimmedTitle, categoryId = categoryId)).copy(
                        type = type,
                        title = trimmedTitle,
                        notes = notes.trim(),
                        categoryId = categoryId,
                        goalId = if (type == PlanItemType.TASK) goalId else null,
                        priority = priority,
                        scheduledDate = scheduledDate,
                        startTime = if (scheduledDate != null && hasTimeBlock) startTime else null,
                        durationMinutes = if (scheduledDate != null && hasTimeBlock) durationMinutes else null,
                        recurrenceRule = if (scheduledDate != null) savedRule else null
                    )
                    onSave(item)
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
                Text(
                    text = if (initialItem == null) "Save" else "Update",
                    style = PeeklyType.headline
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showDatePicker) {
        val initialMillis = (scheduledDate ?: today)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        val pickerColors = DatePickerDefaults.colors(
            containerColor = colors.surface,
            selectedDayContainerColor = colors.accentBlue,
            selectedDayContentColor = if (colors.isDark) Color(0xFF00244D) else Color.White,
            todayDateBorderColor = colors.accentBlue,
            todayContentColor = colors.accentBlue
        )

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            colors = pickerColors,
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            scheduledDate = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Set date", style = PeeklyType.footnote, color = colors.accentBlue)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel", style = PeeklyType.footnote, color = colors.labelSecondary)
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                colors = pickerColors
            )
        }
    }
}

@Composable
private fun EditorLabel(text: String) {
    Text(
        text = text,
        style = PeeklyType.footnote.copy(fontWeight = FontWeight.SemiBold),
        color = PeeklyTheme.colors.labelSecondary
    )
}

@Composable
private fun EditorPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = PeeklyTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) colors.accentBlueContainer else colors.surfaceSecondary)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = PeeklyType.footnote,
            color = if (selected) colors.accentBlueOnContainer else colors.labelPrimary
        )
    }
}
