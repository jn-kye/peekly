package com.peekly.app.ui.dashboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.peekly.app.domain.model.PlanItem
import com.peekly.app.domain.model.PlanItemType
import com.peekly.app.ui.designsystem.ClearSkyHeaderWash
import com.peekly.app.ui.designsystem.PeeklyCheckbox
import com.peekly.app.ui.designsystem.PeeklyEmptyState
import com.peekly.app.ui.designsystem.PeeklyHairlineDivider
import com.peekly.app.ui.designsystem.PeeklyInsetCard
import com.peekly.app.ui.designsystem.PeeklyTheme
import com.peekly.app.ui.designsystem.PeeklyTimeBlock
import com.peekly.app.ui.designsystem.PeeklyType
import com.peekly.app.ui.designsystem.categoryBlockPalette
import com.peekly.app.ui.designsystem.rememberPeeklyShimmerBrush
import com.peekly.app.ui.designsystem.tabular
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun TodayScreen(
    onEditItem: (PlanItem) -> Unit,
    onQuickAddForDate: (LocalDate) -> Unit,
    onSelectedDateChange: (LocalDate) -> Unit = {},
    viewModel: TodayViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.selectedDate) {
        onSelectedDateChange(uiState.selectedDate)
    }
    val colors = PeeklyTheme.colors
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d") }
    val dayLetterFormatter = remember { DateTimeFormatter.ofPattern("EEEEE") }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val isViewingToday = uiState.selectedDate == uiState.today

    var carryOverExpanded by remember { mutableStateOf(false) }
    var tomorrowExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        ClearSkyHeaderWash(
            isDark = colors.isDark,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        AnimatedContent(
            targetState = uiState.isLoading,
            transitionSpec = {
                fadeIn(tween(240)) togetherWith fadeOut(tween(160))
            },
            label = "today_loading_transition"
        ) { loading ->
            if (loading) {
                TodayLoadingSkeleton()
            } else {
                LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 18.dp,
                bottom = 140.dp
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Personalized Clear Sky header with Sun / Moon badge
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiState.greeting,
                            style = PeeklyType.largeTitle,
                            color = if (colors.isDark) Color.White else Color(0xFF0B2545),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = uiState.selectedDate.format(dateFormatter),
                            style = PeeklyType.subheadline.copy(fontWeight = FontWeight.SemiBold).tabular(),
                            color = if (colors.isDark) Color(0xFFB5C8E3) else Color(0xFF2F4F75)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .then(
                                if (colors.isDark) {
                                    Modifier
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.12f))
                                } else {
                                    Modifier
                                        .shadow(
                                            elevation = 6.dp,
                                            shape = CircleShape,
                                            ambientColor = Color(0xFF0F3C82).copy(alpha = 0.14f),
                                            spotColor = Color(0xFF0F3C82).copy(alpha = 0.14f)
                                        )
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.90f))
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (colors.isDark || !uiState.isDaytime) Icons.Rounded.DarkMode else Icons.Rounded.WbSunny,
                            contentDescription = null,
                            tint = if (colors.isDark || !uiState.isDaytime) Color(0xFFFFD97D) else Color(0xFFFFB800),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Inline 7-day pill strip card
            if (uiState.weekDays.isNotEmpty()) {
                item {
                    PeeklyInsetCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            uiState.weekDays.forEach { day ->
                                val selected = day == uiState.selectedDate
                                val pillBg by animateColorAsState(
                                    targetValue = when {
                                        selected && colors.isDark -> Color(0xFF2D81FF)
                                        selected -> Color(0xFF0062CC)
                                        else -> Color.Transparent
                                    },
                                    label = "day_pill_bg"
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(13.dp))
                                        .background(pillBg)
                                        .clickable { viewModel.selectDate(day) }
                                        .padding(vertical = 7.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = day.format(dayLetterFormatter),
                                        style = PeeklyType.caption.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (selected) Color.White else colors.labelSecondary
                                    )
                                    Text(
                                        text = day.dayOfMonth.toString(),
                                        style = PeeklyType.footnote.copy(fontWeight = FontWeight.Bold).tabular(),
                                        color = if (selected) Color.White else colors.labelPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Slim single-row Carry-Over triage card (progressive disclosure, shown on Today)
            if (isViewingToday && uiState.carryOverItems.isNotEmpty()) {
            item {
                val leadItem = uiState.carryOverItems.first()
                val extraCount = uiState.carryOverItems.size - 1
                PeeklyInsetCard(
                    modifier = Modifier.animateContentSize()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { carryOverExpanded = !carryOverExpanded }
                            .padding(start = 15.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(colors.semanticOrangeContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = colors.semanticOrangeText,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = leadItem.title,
                                style = PeeklyType.subheadline.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.labelPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (extraCount > 0) {
                                Text(
                                    text = "+$extraCount more",
                                    style = PeeklyType.caption.tabular(),
                                    color = colors.labelSecondary
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.accentBlueContainer)
                                .clickable { viewModel.moveCarryOverToToday(leadItem.id) }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = "+ Today",
                                style = PeeklyType.footnote,
                                color = colors.accentBlueOnContainer
                            )
                        }
                    }

                    AnimatedVisibility(visible = carryOverExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 15.dp, end = 12.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PeeklyHairlineDivider()
                            uiState.carryOverItems.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = item.title,
                                        style = PeeklyType.footnote,
                                        color = colors.labelPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SmallActionPill("Today") { viewModel.moveCarryOverToToday(item.id) }
                                    SmallActionPill("Tomorrow") { viewModel.moveCarryOverToTomorrow(item.id) }
                                    SmallActionPill("Backlog") { viewModel.moveCarryOverToBacklog(item.id) }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Timed blocks + read-only external calendar events directly on canvas
        if (uiState.todayTimedBlocks.isNotEmpty() || uiState.todayExternalEvents.isNotEmpty()) {
            item {
                val combined = remember(uiState.todayTimedBlocks, uiState.todayExternalEvents) {
                    buildList {
                        uiState.todayTimedBlocks.forEach { inst ->
                            add(
                                TodayTimelineEntry.PeeklyEntry(
                                    sortMinutes = (inst.startTime?.hour ?: 0) * 60 + (inst.startTime?.minute ?: 0),
                                    instance = inst
                                )
                            )
                        }
                        uiState.todayExternalEvents.forEach { ext ->
                            val sortMins = if (ext.isAllDay) -1 else ext.startDateTime.hour * 60 + ext.startDateTime.minute
                            add(TodayTimelineEntry.ExternalEntry(sortMinutes = sortMins, event = ext))
                        }
                    }.sortedBy { it.sortMinutes }
                }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    combined.forEach { entry ->
                        when (entry) {
                            is TodayTimelineEntry.PeeklyEntry -> {
                                val instance = entry.instance
                                val catColor = uiState.categoriesById[instance.item.categoryId]?.colorArgb ?: 0xFF8E8E93L
                                val palette = categoryBlockPalette(catColor, colors.isDark)
                                PeeklyTimeBlock(
                                    title = instance.item.title,
                                    timeLabel = instance.startTime?.format(timeFormatter).orEmpty(),
                                    palette = palette,
                                    isCompleted = instance.isCompleted,
                                    showCheckbox = instance.item.type == PlanItemType.TASK,
                                    onToggleComplete = { viewModel.toggleInstanceComplete(instance) },
                                    onClick = { onEditItem(instance.item) }
                                )
                            }
                            is TodayTimelineEntry.ExternalEntry -> {
                                val ext = entry.event
                                val dashColor = if (colors.isDark) Color(0xFF48484A) else Color(0xFFC7C7CC)
                                val bgColor = if (colors.isDark) Color(0xFF141416) else Color(0xFFF7F7FA)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(bgColor)
                                        .drawBehind {
                                            drawRoundRect(
                                                color = dashColor,
                                                cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                                                style = Stroke(
                                                    width = 1.dp.toPx(),
                                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                                                )
                                            )
                                        }
                                        .padding(horizontal = 18.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = if (ext.isAllDay) "All day" else ext.startDateTime.toLocalTime().format(timeFormatter),
                                        style = PeeklyType.footnote.tabular(),
                                        color = colors.labelSecondary
                                    )
                                    Text(
                                        text = ext.title,
                                        style = PeeklyType.headline,
                                        color = colors.labelSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Flexible untimed tasks in a quiet white/dark inset card
        if (uiState.todayFlexibleTasks.isNotEmpty()) {
            item {
                PeeklyInsetCard {
                    uiState.todayFlexibleTasks.forEachIndexed { index, instance ->
                        val catColor = uiState.categoriesById[instance.item.categoryId]?.colorArgb ?: 0xFF8E8E93L
                        val palette = categoryBlockPalette(catColor, colors.isDark)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onEditItem(instance.item) }
                                .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                                .alpha(if (instance.isCompleted) 0.56f else 1f),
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
                                text = instance.item.title,
                                style = PeeklyType.subheadline.copy(
                                    textDecoration = if (instance.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = colors.labelPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            PeeklyCheckbox(
                                checked = instance.isCompleted,
                                onToggle = { viewModel.toggleInstanceComplete(instance) },
                                borderColor = colors.labelTertiary.copy(alpha = 0.35f),
                                checkedColor = palette.dot,
                                contentDescriptionLabel = "Toggle ${instance.item.title}"
                            )
                        }
                        if (index < uiState.todayFlexibleTasks.lastIndex) {
                            PeeklyHairlineDivider(modifier = Modifier.padding(start = 37.dp))
                        }
                    }
                }
            }
        }

        // Calm empty state when nothing scheduled on selected day
        if (uiState.todayTimedBlocks.isEmpty() && uiState.todayFlexibleTasks.isEmpty() && uiState.todayExternalEvents.isEmpty()) {
            item {
                PeeklyEmptyState(
                    title = if (isViewingToday) "All clear today." else "Open day.",
                    subtitle = "Enjoy the breathing room, or add something when you’re ready.",
                    actionLabel = "Add task",
                    onAction = { onQuickAddForDate(uiState.selectedDate) }
                )
            }
        }

        // Quiet collapsible Tomorrow disclosure row (shown on Today)
        if (isViewingToday) {
            item {
            val chevronRotation by animateFloatAsState(
                targetValue = if (tomorrowExpanded) 90f else 0f,
                label = "tomorrow_chevron"
            )
            PeeklyInsetCard(modifier = Modifier.animateContentSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { tomorrowExpanded = !tomorrowExpanded }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Tomorrow",
                        style = PeeklyType.subheadline.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.labelPrimary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = uiState.tomorrowItems.size.toString(),
                            style = PeeklyType.subheadline.tabular(),
                            color = colors.labelSecondary
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Expand tomorrow",
                            tint = colors.labelSecondary,
                            modifier = Modifier
                                .size(18.dp)
                                .rotate(chevronRotation)
                        )
                    }
                }

                AnimatedVisibility(visible = tomorrowExpanded) {
                    Column {
                        PeeklyHairlineDivider()
                        if (uiState.tomorrowItems.isEmpty()) {
                            Text(
                                text = "Nothing planned yet.",
                                style = PeeklyType.subheadline,
                                color = colors.labelSecondary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                            )
                        } else {
                            uiState.tomorrowItems.forEachIndexed { index, instance ->
                                val catColor = uiState.categoriesById[instance.item.categoryId]?.colorArgb ?: 0xFF8E8E93L
                                val palette = categoryBlockPalette(catColor, colors.isDark)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onEditItem(instance.item) }
                                        .padding(horizontal = 16.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(palette.dot)
                                    )
                                    Text(
                                        text = instance.item.title,
                                        style = PeeklyType.subheadline,
                                        color = colors.labelPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = instance.startTime?.format(timeFormatter) ?: "",
                                        style = PeeklyType.footnote.tabular(),
                                        color = colors.labelSecondary
                                    )
                                }
                                if (index < uiState.tomorrowItems.lastIndex) {
                                    PeeklyHairlineDivider(modifier = Modifier.padding(start = 36.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }
            }
        }
    }
}

@Composable
private fun TodayLoadingSkeleton() {
    val shimmer = rememberPeeklyShimmerBrush()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 20.dp, end = 20.dp, top = 22.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .width(190.dp)
                    .height(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(shimmer)
            )
            Box(
                modifier = Modifier
                    .width(110.dp)
                    .height(16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(shimmer)
            )
        }

        PeeklyInsetCard {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(shimmer)
            )
        }

        repeat(3) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(shimmer)
            )
        }
    }
}

private sealed interface TodayTimelineEntry {
    val sortMinutes: Int
    data class PeeklyEntry(
        override val sortMinutes: Int,
        val instance: com.peekly.app.domain.model.ScheduledInstance
    ) : TodayTimelineEntry
    data class ExternalEntry(
        override val sortMinutes: Int,
        val event: com.peekly.app.domain.model.ExternalCalendarEvent
    ) : TodayTimelineEntry
}

@Composable
private fun SmallActionPill(
    label: String,
    onClick: () -> Unit
) {
    val colors = PeeklyTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surfaceSecondary)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            style = PeeklyType.caption,
            color = colors.labelPrimary
        )
    }
}
