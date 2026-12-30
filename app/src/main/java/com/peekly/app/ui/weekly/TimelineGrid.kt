package com.peekly.app.ui.weekly

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.peekly.app.domain.model.Category
import com.peekly.app.domain.model.ExternalCalendarEvent
import com.peekly.app.domain.model.PlanItem
import com.peekly.app.domain.model.ScheduledInstance
import com.peekly.app.domain.weekly.TimeBlockSpan
import com.peekly.app.domain.weekly.TimelineSnapCalculator
import com.peekly.app.ui.designsystem.PeeklyTheme
import com.peekly.app.ui.designsystem.PeeklyType
import com.peekly.app.ui.designsystem.categoryBlockPalette
import com.peekly.app.ui.designsystem.tabular
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

private const val START_HOUR = TimelineSnapCalculator.DEFAULT_START_HOUR
private const val END_HOUR = TimelineSnapCalculator.DEFAULT_END_HOUR
private val HOUR_LABEL_WIDTH = 46.dp
private val HOUR_HEIGHT_3DAY = 58.dp
private val HOUR_HEIGHT_7DAY = 48.dp

data class TimelineGridMetrics(
    val rootTopLeft: Offset,
    val gridWidthPx: Float,
    val gridHeightPx: Float,
    val hourHeightPx: Float,
    val columnWidthPx: Float,
    val labelWidthPx: Float
)

data class DropPreview(
    val day: LocalDate,
    val time: LocalTime
)

@Composable
fun ThreeDayTimelineGrid(
    days: List<LocalDate>,
    today: LocalDate,
    instancesByDay: Map<LocalDate, List<ScheduledInstance>>,
    externalEventsByDay: Map<LocalDate, List<ExternalCalendarEvent>>,
    categoriesById: Map<Long, Category>,
    scrollState: ScrollState,
    dropPreview: DropPreview?,
    onGridMetricsChanged: (TimelineGridMetrics) -> Unit,
    onEmptySlotTap: (LocalDate, LocalTime) -> Unit,
    onEditItem: (PlanItem) -> Unit,
    onExternalEventTap: (ExternalCalendarEvent) -> Unit,
    onMoveInstance: (ScheduledInstance, LocalDate, LocalTime) -> Unit,
    onResizeInstance: (ScheduledInstance, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PeeklyTheme.colors
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val timeFormatter = remember { DateTimeFormatter.ofPattern("H:mm") }
    val dayDowFormatter = remember { DateTimeFormatter.ofPattern("EEE") }
    val hourHeightPx = with(density) { HOUR_HEIGHT_3DAY.toPx() }
    val labelWidthPx = with(density) { HOUR_LABEL_WIDTH.toPx() }
    val totalHours = END_HOUR - START_HOUR
    val totalGridHeight = HOUR_HEIGHT_3DAY * totalHours
    val nowTime = remember { LocalTime.now() }

    Column(modifier = modifier.fillMaxWidth()) {
        // Day header row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .padding(start = HOUR_LABEL_WIDTH, end = 8.dp, top = 6.dp, bottom = 8.dp)
        ) {
            days.forEach { day ->
                val isToday = day == today
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = day.format(dayDowFormatter),
                        style = PeeklyType.caption,
                        color = if (isToday) colors.accentBlue else colors.labelSecondary
                    )
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (isToday) colors.accentBlue else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = day.dayOfMonth.toString(),
                            style = PeeklyType.subheadline.tabular().copy(fontWeight = FontWeight.SemiBold),
                            color = if (isToday) {
                                if (colors.isDark) Color(0xFF00244D) else Color.White
                            } else colors.labelPrimary
                        )
                    }
                }
            }
        }

        // Compact Flexible / All-Day strip (only shown when at least one day has untimed items)
        val hasFlexible = days.any { day ->
            instancesByDay[day].orEmpty().any { it.startTime == null } ||
                externalEventsByDay[day].orEmpty().any { it.isAllDay }
        }
        if (hasFlexible) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .padding(start = HOUR_LABEL_WIDTH, end = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                days.forEach { day ->
                    val flexItems = instancesByDay[day].orEmpty().filter { it.startTime == null }
                    val allDayExt = externalEventsByDay[day].orEmpty().filter { it.isAllDay }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        flexItems.take(2).forEach { inst ->
                            val catColor = categoriesById[inst.item.categoryId]?.colorArgb ?: 0xFF8E8E93L
                            val palette = categoryBlockPalette(catColor, colors.isDark)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(palette.container)
                                    .clickable { onEditItem(inst.item) }
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = inst.item.title,
                                    style = PeeklyType.caption,
                                    color = palette.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        allDayExt.take(1).forEach { ext ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (colors.isDark) Color(0xFF1A1A1D) else Color(0xFFF4F4F7))
                                    .clickable { onExternalEventTap(ext) }
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = ext.title,
                                    style = PeeklyType.caption,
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

        HorizontalDivider(thickness = 0.5.dp, color = colors.separator)

        // Scrollable Hourly Canvas
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(colors.surface)
                .verticalScroll(scrollState)
                .padding(top = 12.dp, bottom = 104.dp)
        ) {
            val endPadPx = with(density) { 8.dp.toPx() }
            val totalWidthPx = with(density) { maxWidth.toPx() }
            val columnsAreaWidthPx = (totalWidthPx - labelWidthPx - endPadPx).coerceAtLeast(1f)
            val columnWidthPx = columnsAreaWidthPx / days.size.coerceAtLeast(1)
            val columnWidthDp = with(density) { columnWidthPx.toDp() }
            val gridHeightPx = with(density) { totalGridHeight.toPx() }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(totalGridHeight)
                    .onGloballyPositioned { coords ->
                        onGridMetricsChanged(
                            TimelineGridMetrics(
                                rootTopLeft = coords.positionInRoot(),
                                gridWidthPx = columnsAreaWidthPx,
                                gridHeightPx = gridHeightPx,
                                hourHeightPx = hourHeightPx,
                                columnWidthPx = columnWidthPx,
                                labelWidthPx = labelWidthPx
                            )
                        )
                    }
                    .pointerInput(days, columnWidthPx, hourHeightPx) {
                        detectTapGestures { offset ->
                            val relX = offset.x - labelWidthPx
                            if (relX >= 0f) {
                                val day = TimelineSnapCalculator.xOffsetToDay(relX, columnWidthPx, days)
                                val time = TimelineSnapCalculator.yOffsetToSnappedTime(
                                    yPx = offset.y,
                                    hourHeightPx = hourHeightPx,
                                    startHour = START_HOUR,
                                    snapMinutes = 30
                                )
                                onEmptySlotTap(day, time)
                            }
                        }
                    }
            ) {
                // Hour hairline rows + labels
                for (h in 0 until totalHours) {
                    val hour = START_HOUR + h
                    val yOffsetDp = HOUR_HEIGHT_3DAY * h
                    val label = when {
                        hour == 12 -> "12 PM"
                        hour > 12 -> "${hour - 12} PM"
                        else -> "$hour AM"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset(y = yOffsetDp)
                            .padding(end = 8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = label,
                            style = PeeklyType.caption.tabular(),
                            color = colors.labelTertiary,
                            textAlign = TextAlign.End,
                            modifier = Modifier
                                .width(HOUR_LABEL_WIDTH)
                                .padding(end = 7.dp)
                                .offset(y = (-6).dp)
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = if (colors.isDark) Color(0xFF262629) else Color(0xFFECECF1),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Vertical day separators
                for (i in 1 until days.size) {
                    Box(
                        modifier = Modifier
                            .offset(x = HOUR_LABEL_WIDTH + columnWidthDp * i)
                            .width(0.5.dp)
                            .height(totalGridHeight)
                            .background(if (colors.isDark) Color(0xFF222225) else Color(0xFFF3F3F6))
                    )
                }

                // Backlog drag-and-drop preview pill
                if (dropPreview != null) {
                    val dayIdx = days.indexOf(dropPreview.day)
                    if (dayIdx >= 0) {
                        val topPx = TimelineSnapCalculator.timeToYOffset(dropPreview.time, hourHeightPx, START_HOUR)
                        val topDp = with(density) { topPx.toDp() }
                        Box(
                            modifier = Modifier
                                .offset(x = HOUR_LABEL_WIDTH + columnWidthDp * dayIdx + 3.dp, y = topDp)
                                .width(columnWidthDp - 6.dp)
                                .height(HOUR_HEIGHT_3DAY)
                                .clip(RoundedCornerShape(11.dp))
                                .background(colors.accentBlueContainer.copy(alpha = 0.85f))
                                .drawBehind {
                                    drawRoundRect(
                                        color = colors.accentBlue,
                                        cornerRadius = CornerRadius(11.dp.toPx(), 11.dp.toPx()),
                                        style = Stroke(
                                            width = 1.5.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                                        )
                                    )
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = dropPreview.time.format(timeFormatter),
                                style = PeeklyType.caption.tabular().copy(fontWeight = FontWeight.Bold),
                                color = colors.accentBlueOnContainer
                            )
                        }
                    }
                }

                // Day columns with overlap layout for both Peekly + external events
                days.forEachIndexed { dayIndex, day ->
                    val timedPeekly = instancesByDay[day].orEmpty().filter { it.startTime != null }
                    val timedExt = externalEventsByDay[day].orEmpty().filter { !it.isAllDay }

                    val spans = buildList {
                        timedPeekly.forEachIndexed { idx, inst ->
                            val st = inst.startTime!!
                            val startMin = st.hour * 60 + st.minute
                            val dur = (inst.durationMinutes ?: 60).coerceAtLeast(15)
                            add(TimeBlockSpan("p_${inst.item.id}_$idx", startMin, (startMin + dur).coerceAtMost(24 * 60)))
                        }
                        timedExt.forEachIndexed { idx, ext ->
                            val startDt = if (ext.startDateTime.toLocalDate().isBefore(day)) LocalTime.of(START_HOUR, 0) else ext.startDateTime.toLocalTime()
                            val endDt = if (ext.endDateTime.toLocalDate().isAfter(day)) LocalTime.of(23, 59) else ext.endDateTime.toLocalTime()
                            val sMin = (startDt.hour * 60 + startDt.minute).coerceAtLeast(START_HOUR * 60)
                            val eMin = (endDt.hour * 60 + endDt.minute).coerceAtLeast(sMin + 30)
                            add(TimeBlockSpan("e_${ext.eventId}_$idx", sMin, eMin))
                        }
                    }
                    val placements = TimelineSnapCalculator.computeOverlapLayout(spans)

                    // External events (read-only dashed blocks)
                    timedExt.forEachIndexed { idx, ext ->
                        val placement = placements["e_${ext.eventId}_$idx"] ?: return@forEachIndexed
                        val clampedStart = if (ext.startDateTime.toLocalDate().isBefore(day)) {
                            LocalTime.of(START_HOUR, 0)
                        } else {
                            ext.startDateTime.toLocalTime().let {
                                if (it.hour < START_HOUR) LocalTime.of(START_HOUR, 0) else it
                            }
                        }
                        val clampedEnd = if (ext.endDateTime.toLocalDate().isAfter(day)) {
                            LocalTime.of(23, 59)
                        } else ext.endDateTime.toLocalTime()
                        val durationMin = ChronoUnit.MINUTES.between(clampedStart, clampedEnd).toInt().coerceAtLeast(25)
                        val topPx = TimelineSnapCalculator.timeToYOffset(clampedStart, hourHeightPx, START_HOUR)
                        val heightPx = (durationMin / 60f) * hourHeightPx
                        val subColW = columnWidthPx / placement.totalColumns
                        val xPx = labelWidthPx + dayIndex * columnWidthPx + placement.columnIndex * subColW

                        val dashColor = if (colors.isDark) Color(0xFF48484A) else Color(0xFFC7C7CC)
                        val extBg = if (colors.isDark) Color(0xFF161619) else Color(0xFFF7F7FA)

                        Box(
                            modifier = Modifier
                                .offset { IntOffset((xPx + 4f).roundToInt(), topPx.roundToInt()) }
                                .width(with(density) { (subColW - 8f).coerceAtLeast(20f).toDp() })
                                .height(with(density) { heightPx.coerceAtLeast(24f).toDp() })
                                .clip(RoundedCornerShape(10.dp))
                                .background(extBg)
                                .drawBehind {
                                    drawRoundRect(
                                        color = dashColor,
                                        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                                        style = Stroke(
                                            width = 1.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                                        )
                                    )
                                }
                                .clickable { onExternalEventTap(ext) }
                                .padding(horizontal = 7.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = ext.title,
                                style = PeeklyType.caption.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.labelSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Peekly draggable & resizable blocks
                    timedPeekly.forEachIndexed { idx, inst ->
                        val placement = placements["p_${inst.item.id}_$idx"] ?: return@forEachIndexed
                        val st = inst.startTime!!
                        if (st.hour < START_HOUR) return@forEachIndexed
                        val baseDuration = (inst.durationMinutes ?: 60).coerceAtLeast(30)
                        val catColor = categoriesById[inst.item.categoryId]?.colorArgb ?: 0xFF8E8E93L
                        val palette = categoryBlockPalette(catColor, colors.isDark)

                        val baseTopPx = TimelineSnapCalculator.timeToYOffset(st, hourHeightPx, START_HOUR)
                        val subColW = columnWidthPx / placement.totalColumns
                        val baseXPx = labelWidthPx + dayIndex * columnWidthPx + placement.columnIndex * subColW

                        var isDragging by remember(inst.item.id, inst.occurrenceDate) { mutableStateOf(false) }
                        var dragDeltaX by remember(inst.item.id, inst.occurrenceDate) { mutableFloatStateOf(0f) }
                        var dragDeltaY by remember(inst.item.id, inst.occurrenceDate) { mutableFloatStateOf(0f) }
                        var lastSnappedKey by remember { mutableStateOf("") }

                        var isResizing by remember(inst.item.id, inst.occurrenceDate) { mutableStateOf(false) }
                        var resizeDeltaY by remember(inst.item.id, inst.occurrenceDate) { mutableFloatStateOf(0f) }

                        val previewDuration = if (isResizing) {
                            TimelineSnapCalculator.snapDurationDelta(baseDuration, resizeDeltaY, hourHeightPx)
                        } else baseDuration

                        val displayHeightPx = (previewDuration / 60f) * hourHeightPx
                        val currentTopPx = baseTopPx + dragDeltaY
                        val currentXPx = baseXPx + dragDeltaX

                        val previewTime = if (isDragging) {
                            TimelineSnapCalculator.yOffsetToSnappedTime(currentTopPx, hourHeightPx, START_HOUR, 15)
                        } else st
                        val previewDay = if (isDragging) {
                            TimelineSnapCalculator.xOffsetToDay(currentXPx - labelWidthPx + subColW / 2f, columnWidthPx, days)
                        } else day

                        Box(
                            modifier = Modifier
                                .offset { IntOffset((currentXPx + 4f).roundToInt(), currentTopPx.roundToInt()) }
                                .width(with(density) { (subColW - 8f).coerceAtLeast(24f).toDp() })
                                .height(with(density) { displayHeightPx.coerceAtLeast(30f).toDp() })
                                .alpha(if (inst.isCompleted && !isDragging) 0.56f else 1f)
                                .clip(RoundedCornerShape(11.dp))
                                .background(palette.container)
                                .pointerInput(inst.item.id, inst.occurrenceDate, columnWidthPx, hourHeightPx) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            isDragging = true
                                            dragDeltaX = 0f
                                            dragDeltaY = 0f
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragDeltaX += dragAmount.x
                                            dragDeltaY += dragAmount.y
                                            val snappedTime = TimelineSnapCalculator.yOffsetToSnappedTime(
                                                baseTopPx + dragDeltaY,
                                                hourHeightPx,
                                                START_HOUR,
                                                15
                                            )
                                            val snappedDay = TimelineSnapCalculator.xOffsetToDay(
                                                baseXPx + dragDeltaX - labelWidthPx + subColW / 2f,
                                                columnWidthPx,
                                                days
                                            )
                                            val key = "$snappedDay|$snappedTime"
                                            if (key != lastSnappedKey) {
                                                lastSnappedKey = key
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        },
                                        onDragEnd = {
                                            val targetDay = TimelineSnapCalculator.xOffsetToDay(
                                                baseXPx + dragDeltaX - labelWidthPx + subColW / 2f,
                                                columnWidthPx,
                                                days
                                            )
                                            val targetTime = TimelineSnapCalculator.yOffsetToSnappedTime(
                                                baseTopPx + dragDeltaY,
                                                hourHeightPx,
                                                START_HOUR,
                                                15
                                            )
                                            isDragging = false
                                            dragDeltaX = 0f
                                            dragDeltaY = 0f
                                            onMoveInstance(inst, targetDay, targetTime)
                                        },
                                        onDragCancel = {
                                            isDragging = false
                                            dragDeltaX = 0f
                                            dragDeltaY = 0f
                                        }
                                    )
                                }
                                .clickable { onEditItem(inst.item) }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Text(
                                    text = inst.item.title,
                                    style = PeeklyType.caption.copy(
                                        fontWeight = FontWeight.Bold,
                                        textDecoration = if (inst.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    color = palette.title,
                                    maxLines = if (previewDuration >= 60) 2 else 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (previewDuration >= 45 || isDragging || isResizing) {
                                    Text(
                                        text = if (isResizing) {
                                            "${previewDuration}m"
                                        } else {
                                            previewTime.format(timeFormatter)
                                        },
                                        style = PeeklyType.caption.tabular(),
                                        color = palette.time,
                                        maxLines = 1
                                    )
                                }
                            }

                            // Subtle bottom drag-to-resize handle
                            if (previewDuration >= 30 && !isDragging) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .height(14.dp)
                                        .pointerInput(inst.item.id, inst.occurrenceDate, hourHeightPx) {
                                            detectDragGestures(
                                                onDragStart = {
                                                    isResizing = true
                                                    resizeDeltaY = 0f
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    resizeDeltaY += dragAmount.y
                                                },
                                                onDragEnd = {
                                                    val finalDuration = TimelineSnapCalculator.snapDurationDelta(
                                                        baseDuration,
                                                        resizeDeltaY,
                                                        hourHeightPx
                                                    )
                                                    isResizing = false
                                                    resizeDeltaY = 0f
                                                    if (finalDuration != baseDuration) {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        onResizeInstance(inst, finalDuration)
                                                    }
                                                },
                                                onDragCancel = {
                                                    isResizing = false
                                                    resizeDeltaY = 0f
                                                }
                                            )
                                        },
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(bottom = 3.dp)
                                            .width(18.dp)
                                            .height(2.5.dp)
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(palette.time.copy(alpha = 0.28f))
                                    )
                                }
                            }
                        }

                        // Subtle target day highlight during cross-day drag
                        if (isDragging && previewDay != day) {
                            val targetIdx = days.indexOf(previewDay)
                            if (targetIdx >= 0) {
                                val targetTopPx = TimelineSnapCalculator.timeToYOffset(previewTime, hourHeightPx, START_HOUR)
                                Box(
                                    modifier = Modifier
                                        .offset {
                                            IntOffset(
                                                (labelWidthPx + targetIdx * columnWidthPx + 4f).roundToInt(),
                                                targetTopPx.roundToInt()
                                            )
                                        }
                                        .width(with(density) { (columnWidthPx - 8f).toDp() })
                                        .height(with(density) { displayHeightPx.coerceAtLeast(30f).toDp() })
                                        .drawBehind {
                                            drawRoundRect(
                                                color = colors.accentBlue,
                                                cornerRadius = CornerRadius(11.dp.toPx(), 11.dp.toPx()),
                                                style = Stroke(
                                                    width = 1.5.dp.toPx(),
                                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                                                )
                                            )
                                        }
                                )
                            }
                        }
                    }
                }

                // Current-time blue line restricted strictly inside Today's column
                val todayIdx = days.indexOf(today)
                if (todayIdx >= 0 && nowTime.hour >= START_HOUR) {
                    val nowYPx = TimelineSnapCalculator.timeToYOffset(nowTime, hourHeightPx, START_HOUR)
                    val nowStartX = labelWidthPx + todayIdx * columnWidthPx
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(nowStartX.roundToInt(), (nowYPx - 3f).roundToInt()) }
                            .width(columnWidthDp)
                            .height(7.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(colors.accentBlue)
                        )
                        Box(
                            modifier = Modifier
                                .offset(x = (-3).dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(colors.accentBlue)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SevenDayOverviewGrid(
    days: List<LocalDate>,
    today: LocalDate,
    instancesByDay: Map<LocalDate, List<ScheduledInstance>>,
    externalEventsByDay: Map<LocalDate, List<ExternalCalendarEvent>>,
    categoriesById: Map<Long, Category>,
    scrollState: ScrollState,
    onDayClick: (LocalDate) -> Unit,
    onEditItem: (PlanItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PeeklyTheme.colors
    val density = LocalDensity.current
    val dowFormatter = remember { DateTimeFormatter.ofPattern("EEEEE") }
    val labelW = 36.dp
    val hourHeightPx = with(density) { HOUR_HEIGHT_7DAY.toPx() }
    val labelWidthPx = with(density) { labelW.toPx() }
    val totalHours = END_HOUR - START_HOUR
    val totalHeight = HOUR_HEIGHT_7DAY * totalHours

    Column(modifier = modifier.fillMaxWidth()) {
        // 7-day header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .padding(start = labelW, end = 8.dp, top = 6.dp, bottom = 8.dp)
        ) {
            days.forEach { day ->
                val isToday = day == today
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onDayClick(day) }
                        .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = day.format(dowFormatter),
                        style = PeeklyType.caption,
                        color = if (isToday) colors.accentBlue else colors.labelSecondary
                    )
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(if (isToday) colors.accentBlue else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = day.dayOfMonth.toString(),
                            style = PeeklyType.caption.tabular().copy(fontWeight = FontWeight.Bold),
                            color = if (isToday) {
                                if (colors.isDark) Color(0xFF00244D) else Color.White
                            } else colors.labelPrimary
                        )
                    }
                }
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = colors.separator)

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(colors.surface)
                .verticalScroll(scrollState)
                .padding(top = 12.dp, bottom = 92.dp)
        ) {
            val endPadPx = with(density) { 8.dp.toPx() }
            val totalWidthPx = with(density) { maxWidth.toPx() }
            val colWidthPx = (totalWidthPx - labelWidthPx - endPadPx).coerceAtLeast(1f) / 7f
            val colWidthDp = with(density) { colWidthPx.toDp() }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(totalHeight)
            ) {
                // Today subtle column wash
                val todayIdx = days.indexOf(today)
                if (todayIdx >= 0) {
                    Box(
                        modifier = Modifier
                            .offset(x = labelW + colWidthDp * todayIdx)
                            .width(colWidthDp)
                            .fillMaxHeight()
                            .background(colors.accentBlue.copy(alpha = if (colors.isDark) 0.06f else 0.04f))
                    )
                }

                // Hour lines
                for (h in 0 until totalHours) {
                    val hour = START_HOUR + h
                    val label = when {
                        hour == 12 -> "12p"
                        hour > 12 -> "${hour - 12}p"
                        else -> "${hour}a"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset(y = HOUR_HEIGHT_7DAY * h)
                            .padding(end = 8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = label,
                            style = PeeklyType.caption.tabular(),
                            color = colors.labelTertiary,
                            textAlign = TextAlign.End,
                            modifier = Modifier
                                .width(labelW)
                                .padding(end = 5.dp)
                                .offset(y = (-6).dp)
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = if (colors.isDark) Color(0xFF242427) else Color(0xFFEFEFF4),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Pure pastel color-coded mini blocks
                days.forEachIndexed { idx, day ->
                    val extEvents = externalEventsByDay[day].orEmpty().filter { !it.isAllDay }
                    extEvents.forEach { ext ->
                        val startT = if (ext.startDateTime.toLocalDate().isBefore(day)) LocalTime.of(START_HOUR, 0) else ext.startDateTime.toLocalTime()
                        val endT = if (ext.endDateTime.toLocalDate().isAfter(day)) LocalTime.of(23, 59) else ext.endDateTime.toLocalTime()
                        val durMin = ChronoUnit.MINUTES.between(startT, endT).toInt().coerceAtLeast(30)
                        val topPx = TimelineSnapCalculator.timeToYOffset(startT, hourHeightPx, START_HOUR)
                        val heightPx = (durMin / 60f) * hourHeightPx
                        Box(
                            modifier = Modifier
                                .offset { IntOffset((labelWidthPx + idx * colWidthPx + 4f).roundToInt(), topPx.roundToInt()) }
                                .width(with(density) { (colWidthPx - 8f).coerceAtLeast(10f).toDp() })
                                .height(with(density) { heightPx.coerceAtLeast(16f).toDp() })
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (colors.isDark) Color(0xFF1A1A1D) else Color(0xFFF2F2F6))
                                .clickable { onDayClick(day) }
                        )
                    }

                    val timed = instancesByDay[day].orEmpty().filter { it.startTime != null }
                    timed.forEach { inst ->
                        val st = inst.startTime!!
                        if (st.hour < START_HOUR) return@forEach
                        val dur = (inst.durationMinutes ?: 60).coerceAtLeast(30)
                        val topPx = TimelineSnapCalculator.timeToYOffset(st, hourHeightPx, START_HOUR)
                        val heightPx = (dur / 60f) * hourHeightPx
                        val catColor = categoriesById[inst.item.categoryId]?.colorArgb ?: 0xFF8E8E93L
                        val palette = categoryBlockPalette(catColor, colors.isDark)
                        Box(
                            modifier = Modifier
                                .offset { IntOffset((labelWidthPx + idx * colWidthPx + 4f).roundToInt(), topPx.roundToInt()) }
                                .width(with(density) { (colWidthPx - 8f).coerceAtLeast(10f).toDp() })
                                .height(with(density) { heightPx.coerceAtLeast(16f).toDp() })
                                .alpha(if (inst.isCompleted) 0.48f else 1f)
                                .clip(RoundedCornerShape(7.dp))
                                .background(palette.container)
                                .clickable { onEditItem(inst.item) }
                        )
                    }
                }
            }
        }
    }
}
