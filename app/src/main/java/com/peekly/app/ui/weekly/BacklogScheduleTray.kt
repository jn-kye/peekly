package com.peekly.app.ui.weekly

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.peekly.app.domain.model.Category
import com.peekly.app.domain.model.PlanItem
import com.peekly.app.ui.designsystem.PeeklyTheme
import com.peekly.app.ui.designsystem.PeeklyType
import com.peekly.app.ui.designsystem.categoryBlockPalette
import com.peekly.app.ui.designsystem.tabular
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Calm peeking Backlog tray above the bottom navigation bar.
 * Chips support both direct long-press drag onto the 3-Day timeline
 * and 1-tap quick scheduling for effortless one-handed use.
 */
@Composable
fun BacklogScheduleTray(
    items: List<PlanItem>,
    categoriesById: Map<Long, Category>,
    draggingItemId: Long?,
    onChipTap: (PlanItem) -> Unit,
    onDragStart: (PlanItem, Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PeeklyTheme.colors
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (colors.isDark) 12.dp else 10.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.08f),
                spotColor = Color.Black.copy(alpha = 0.08f)
            )
            .then(
                if (colors.isDark) {
                    Modifier.border(0.5.dp, colors.separator, shape)
                } else Modifier
            ),
        shape = shape,
        color = colors.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(colors.separator)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Backlog",
                    style = PeeklyType.footnote.copy(fontWeight = FontWeight.Bold),
                    color = colors.labelPrimary
                )
                if (items.isNotEmpty()) {
                    Text(
                        text = items.size.toString(),
                        style = PeeklyType.caption.tabular(),
                        color = colors.labelSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(9.dp))

            if (items.isEmpty()) {
                Text(
                    text = "Inbox clear",
                    style = PeeklyType.footnote,
                    color = colors.labelSecondary,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    items.forEach { item ->
                        val catColor = categoriesById[item.categoryId]?.colorArgb ?: 0xFF8E8E93L
                        val palette = categoryBlockPalette(catColor, colors.isDark)
                        var chipRootPos by remember { mutableStateOf(Offset.Zero) }
                        val isBeingDragged = draggingItemId == item.id

                        Row(
                            modifier = Modifier
                                .onGloballyPositioned { coords ->
                                    chipRootPos = coords.positionInRoot()
                                }
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isBeingDragged) colors.accentBlueContainer else colors.surfaceSecondary
                                )
                                .pointerInput(item.id) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { localOffset ->
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onDragStart(item, chipRootPos + localOffset)
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            onDragMove(chipRootPos + change.position)
                                        },
                                        onDragEnd = { onDragEnd() },
                                        onDragCancel = { onDragCancel() }
                                    )
                                }
                                .clickable { onChipTap(item) }
                                .padding(horizontal = 13.dp, vertical = 10.dp),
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
                                text = item.title,
                                style = PeeklyType.footnote.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.labelPrimary,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickScheduleSheet(
    item: PlanItem,
    days: List<LocalDate>,
    today: LocalDate,
    onSchedule: (date: LocalDate, startTime: LocalTime?, durationMinutes: Int?) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = PeeklyTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dayFormatter = remember { DateTimeFormatter.ofPattern("EEE d") }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }

    var selectedDay by remember { mutableStateOf(days.firstOrNull() ?: today) }
    var selectedTime by remember { mutableStateOf<LocalTime?>(LocalTime.of(9, 0)) }
    var selectedDuration by remember { mutableStateOf(60) }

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
            Text(
                text = item.title,
                style = PeeklyType.title3,
                color = colors.labelPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Day row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                days.forEach { day ->
                    val selected = day == selectedDay
                    val label = if (day == today) "Today" else day.format(dayFormatter)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) colors.accentBlueContainer else colors.surfaceSecondary)
                            .clickable { selectedDay = day }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = label,
                            style = PeeklyType.footnote.tabular(),
                            color = if (selected) colors.accentBlueOnContainer else colors.labelPrimary
                        )
                    }
                }
            }

            // Time slots
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selectedTime == null) colors.accentBlueContainer else colors.surfaceSecondary)
                        .clickable { selectedTime = null }
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                ) {
                    Text(
                        text = "Flexible",
                        style = PeeklyType.footnote,
                        color = if (selectedTime == null) colors.accentBlueOnContainer else colors.labelPrimary
                    )
                }
                listOf(8, 9, 10, 11, 13, 14, 15, 16, 18, 20).forEach { hour ->
                    val t = LocalTime.of(hour, 0)
                    val selected = selectedTime == t
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) colors.accentBlueContainer else colors.surfaceSecondary)
                            .clickable { selectedTime = t }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = t.format(timeFormatter),
                            style = PeeklyType.footnote.tabular(),
                            color = if (selected) colors.accentBlueOnContainer else colors.labelPrimary
                        )
                    }
                }
            }

            if (selectedTime != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30 to "30m", 60 to "1h", 90 to "1.5h", 120 to "2h").forEach { (mins, lbl) ->
                        val selected = selectedDuration == mins
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (selected) colors.accentBlueContainer else colors.surfaceSecondary)
                                .clickable { selectedDuration = mins }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = lbl,
                                style = PeeklyType.footnote.tabular(),
                                color = if (selected) colors.accentBlueOnContainer else colors.labelPrimary
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    onSchedule(
                        selectedDay,
                        selectedTime,
                        if (selectedTime != null) selectedDuration else null
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accentBlue,
                    contentColor = if (colors.isDark) Color(0xFF00244D) else Color.White
                )
            ) {
                Text("Schedule", style = PeeklyType.headline)
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
