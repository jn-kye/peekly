package com.peekly.app.ui.weekly

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.peekly.app.domain.model.ExternalCalendarEvent
import com.peekly.app.domain.model.PlanItem
import com.peekly.app.domain.weekly.TimelineSnapCalculator
import com.peekly.app.ui.designsystem.PeeklyTheme
import com.peekly.app.ui.designsystem.PeeklyType
import com.peekly.app.ui.designsystem.categoryBlockPalette
import com.peekly.app.ui.designsystem.tabular
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
fun WeekScreen(
    onEditItem: (PlanItem) -> Unit,
    onEmptySlotTap: (LocalDate, LocalTime) -> Unit,
    onShowMessage: (String) -> Unit,
    viewModel: WeekViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PeeklyTheme.colors
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current

    val monthFormatter = remember { DateTimeFormatter.ofPattern("MMM yyyy") }
    val shortRangeFormatter = remember { DateTimeFormatter.ofPattern("MMM d") }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }

    val timelineScroll = rememberScrollState()
    val sevenDayScroll = rememberScrollState()

    // Scroll initially to 8 AM so the morning block is centered cleanly
    LaunchedEffect(Unit) {
        val targetPx = with(density) { (58.dp * 2).toPx() }.roundToInt()
        timelineScroll.scrollTo(targetPx)
        sevenDayScroll.scrollTo(with(density) { (48.dp * 2).toPx() }.roundToInt())
    }

    LaunchedEffect(Unit) {
        viewModel.refreshExternalCalendars()
    }

    var containerRootOffset by remember { mutableStateOf(Offset.Zero) }
    var gridMetrics by remember { mutableStateOf<TimelineGridMetrics?>(null) }

    var draggingBacklogItem by remember { mutableStateOf<PlanItem?>(null) }
    var dragFingerRootPos by remember { mutableStateOf(Offset.Zero) }
    var dropPreview by remember { mutableStateOf<DropPreview?>(null) }
    var lastSnapKey by remember { mutableStateOf("") }

    var quickScheduleItem by remember { mutableStateOf<PlanItem?>(null) }

    fun updateDropPreview(rootPos: Offset) {
        val metrics = gridMetrics ?: return
        val relX = rootPos.x - metrics.rootTopLeft.x - metrics.labelWidthPx
        val relY = rootPos.y - metrics.rootTopLeft.y
        if (relX in 0f..metrics.gridWidthPx && relY in -20f..(metrics.gridHeightPx + 20f)) {
            val day = TimelineSnapCalculator.xOffsetToDay(relX, metrics.columnWidthPx, uiState.visibleDays)
            val time = TimelineSnapCalculator.yOffsetToSnappedTime(
                yPx = relY,
                hourHeightPx = metrics.hourHeightPx,
                startHour = TimelineSnapCalculator.DEFAULT_START_HOUR,
                snapMinutes = 15
            )
            val key = "$day|$time"
            if (key != lastSnapKey) {
                lastSnapKey = key
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            dropPreview = DropPreview(day = day, time = time)
        } else {
            dropPreview = null
        }
    }

    val rangeLabel = remember(uiState.viewMode, uiState.visibleDays) {
        if (uiState.viewMode == WeekViewMode.THREE_DAY) {
            uiState.visibleDays.first().format(monthFormatter)
        } else {
            val first = uiState.visibleDays.first()
            val last = uiState.visibleDays.last()
            "${first.format(shortRangeFormatter)} – ${last.dayOfMonth}"
        }
    }

    val handleExternalTap: (ExternalCalendarEvent) -> Unit = { ext ->
        val timeText = if (ext.isAllDay) {
            "All day"
        } else {
            "${ext.startDateTime.toLocalTime().format(timeFormatter)} – ${ext.endDateTime.toLocalTime().format(timeFormatter)}"
        }
        onShowMessage("${ext.title} · $timeText")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface)
            .onGloballyPositioned { coords ->
                containerRootOffset = coords.positionInRoot()
            }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top chrome
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Week",
                        style = PeeklyType.largeTitle,
                        color = colors.labelPrimary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable { viewModel.shiftWindow(-1) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous", tint = colors.labelSecondary)
                        }
                        Text(
                            text = rangeLabel,
                            style = PeeklyType.footnote.tabular(),
                            color = colors.labelSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { viewModel.jumpToToday() }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable { viewModel.shiftWindow(1) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Next", tint = colors.labelSecondary)
                        }
                    }
                }

                // Segmented control: 3-Day | 7-Day
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.canvas)
                        .padding(3.dp)
                ) {
                    listOf(WeekViewMode.THREE_DAY to "3-Day", WeekViewMode.SEVEN_DAY to "7-Day").forEach { (mode, label) ->
                        val selected = uiState.viewMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) colors.surface else Color.Transparent)
                                .clickable { viewModel.setViewMode(mode) }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = PeeklyType.footnote,
                                color = if (selected) colors.labelPrimary else colors.labelSecondary
                            )
                        }
                    }
                }
            }

            if (uiState.viewMode == WeekViewMode.THREE_DAY) {
                ThreeDayTimelineGrid(
                    days = uiState.visibleDays,
                    today = uiState.today,
                    instancesByDay = uiState.instancesByDay,
                    externalEventsByDay = uiState.externalEventsByDay,
                    categoriesById = uiState.categoriesById,
                    scrollState = timelineScroll,
                    dropPreview = dropPreview,
                    onGridMetricsChanged = { gridMetrics = it },
                    onEmptySlotTap = onEmptySlotTap,
                    onEditItem = onEditItem,
                    onExternalEventTap = handleExternalTap,
                    onMoveInstance = { inst, day, time ->
                        viewModel.moveInstance(inst, day, time)
                    },
                    onResizeInstance = { inst, newDur ->
                        viewModel.resizeInstance(inst, newDur)
                    },
                    modifier = Modifier.weight(1f)
                )
            } else {
                SevenDayOverviewGrid(
                    days = uiState.visibleDays,
                    today = uiState.today,
                    instancesByDay = uiState.instancesByDay,
                    externalEventsByDay = uiState.externalEventsByDay,
                    categoriesById = uiState.categoriesById,
                    scrollState = sevenDayScroll,
                    onDayClick = { day -> viewModel.focusDayInThreeDay(day) },
                    onEditItem = onEditItem,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Pull-up peeking Backlog tray in 3-Day mode
        if (uiState.viewMode == WeekViewMode.THREE_DAY) {
            BacklogScheduleTray(
                items = uiState.backlogItems,
                categoriesById = uiState.categoriesById,
                draggingItemId = draggingBacklogItem?.id,
                onChipTap = { item -> quickScheduleItem = item },
                onDragStart = { item, rootPos ->
                    draggingBacklogItem = item
                    dragFingerRootPos = rootPos
                    updateDropPreview(rootPos)
                },
                onDragMove = { rootPos ->
                    dragFingerRootPos = rootPos
                    updateDropPreview(rootPos)
                },
                onDragEnd = {
                    val item = draggingBacklogItem
                    val target = dropPreview
                    if (item != null && target != null) {
                        viewModel.scheduleBacklogItem(item.id, target.day, target.time)
                    }
                    draggingBacklogItem = null
                    dropPreview = null
                    lastSnapKey = ""
                },
                onDragCancel = {
                    draggingBacklogItem = null
                    dropPreview = null
                    lastSnapKey = ""
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 62.dp)
            )
        }

        // Ghost floating chip while dragging from Backlog tray
        val activeDrag = draggingBacklogItem
        if (activeDrag != null) {
            val catColor = uiState.categoriesById[activeDrag.categoryId]?.colorArgb ?: 0xFF8E8E93L
            val palette = categoryBlockPalette(catColor, colors.isDark)
            val localPos = dragFingerRootPos - containerRootOffset
            val previewText = dropPreview?.time?.format(timeFormatter)

            Row(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (localPos.x - 64f).roundToInt(),
                            (localPos.y - 72f).roundToInt()
                        )
                    }
                    .shadow(10.dp, RoundedCornerShape(999.dp))
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.container)
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(palette.dot)
                )
                Text(
                    text = if (previewText != null) "${activeDrag.title} · $previewText" else activeDrag.title,
                    style = PeeklyType.footnote.tabular().copy(fontWeight = FontWeight.Bold),
                    color = palette.title
                )
            }
        }
    }

    quickScheduleItem?.let { item ->
        QuickScheduleSheet(
            item = item,
            days = (0L..6L).map { uiState.today.plusDays(it) },
            today = uiState.today,
            onSchedule = { date, startTime, duration ->
                viewModel.scheduleBacklogItem(item.id, date, startTime, duration)
                quickScheduleItem = null
            },
            onDismiss = { quickScheduleItem = null }
        )
    }
}
