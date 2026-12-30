package com.peekly.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import com.peekly.app.MainActivity
import com.peekly.app.domain.model.PlanItemType
import com.peekly.app.domain.model.ScheduledInstance
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private data class WidgetDaySummary(
    val offset: Int,
    val date: LocalDate,
    val dayLetter: String,
    val dayNumber: String,
    val barColors: List<Long>,
    val instances: List<ScheduledInstance>
)

private data class WidgetUiModel(
    val days: List<WidgetDaySummary>,
    val categoriesById: Map<Long, Long>
)

class PeeklyGlanceWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition

    override val sizeMode = SizeMode.Responsive(
        setOf(
            DpSize(250.dp, 180.dp),
            DpSize(250.dp, 260.dp),
            DpSize(300.dp, 320.dp)
        )
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            PeeklyWidgetEntryPoint::class.java
        )
        val today = LocalDate.now()
        val endDate = today.plusDays(6)
        val categories = entryPoint.categoryRepository().observeAll().first()
        val catColors = categories.associate { it.id to it.colorArgb }
        val schedule = entryPoint.planRepository().observeSchedule(today, endDate).first()
        val byDay = schedule.groupBy { it.occurrenceDate }
        val dowFormatter = DateTimeFormatter.ofPattern("EEEEE")

        val days = (0..6).map { offset ->
            val date = today.plusDays(offset.toLong())
            val dayItems = byDay[date].orEmpty()
            WidgetDaySummary(
                offset = offset,
                date = date,
                dayLetter = date.format(dowFormatter),
                dayNumber = date.dayOfMonth.toString(),
                barColors = dayItems.take(3).map { catColors[it.item.categoryId] ?: 0xFF8E8E93L },
                instances = dayItems
            )
        }
        val model = WidgetUiModel(days = days, categoriesById = catColors)

        provideContent {
            val prefs = currentState<Preferences>()
            val selectedOffset = (prefs[PeeklyWidgetKeys.SelectedDayOffsetPrefKey] ?: 0).coerceIn(0, 6)
            PeeklyWidgetContent(
                context = context,
                model = model,
                selectedOffset = selectedOffset
            )
        }
    }
}

@Composable
private fun PeeklyWidgetContent(
    context: Context,
    model: WidgetUiModel,
    selectedOffset: Int
) {
    val bg = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF1C1C1E))
    val skyHeadBg = ColorProvider(day = Color(0xFF1B72E6), night = Color(0xFF15386B))
    val skyHeadBtnBg = ColorProvider(day = Color(0x3DFFFFFF), night = Color(0x2EFFFFFF))
    val skyHeadFg = ColorProvider(day = Color.White, night = Color.White)
    val rowBg = ColorProvider(day = Color(0xFFF6F7FB), night = Color(0xFF26262A))
    val pillSelectedBg = ColorProvider(day = Color(0xFFE3F0FF), night = Color(0xFF1A2F47))
    val dividerColor = ColorProvider(day = Color(0xFFE5E5EA), night = Color(0xFF333338))
    val textPrimary = ColorProvider(day = Color(0xFF000000), night = Color(0xFFFFFFFF))
    val textSecondary = ColorProvider(day = Color(0xFF525257), night = Color(0xFFAEAEB2))
    val accentBlue = ColorProvider(day = Color(0xFF0062CC), night = Color(0xFF64B5FF))
    val checkBorderBg = ColorProvider(day = Color(0xFFD1D1D6), night = Color(0xFF48484A))

    val selectedDay = model.days.getOrElse(selectedOffset) { model.days.first() }
    val dayTitleFormatter = DateTimeFormatter.ofPattern("EEE d")
    val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    val quickAddIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(MainActivity.EXTRA_OPEN_QUICK_ADD, true)
    }
    val voiceIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(MainActivity.EXTRA_OPEN_VOICE, true)
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .background(bg)
    ) {
        // Sky-blue header band: white rounded P badge + Peekly title + glass + / Mic buttons
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(skyHeadBg)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .size(22.dp)
                    .cornerRadius(7.dp)
                    .background(ColorProvider(day = Color.White, night = Color.White)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "P",
                    style = TextStyle(
                        color = ColorProvider(day = Color(0xFF1B72E6), night = Color(0xFF15386B)),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            Spacer(modifier = GlanceModifier.width(8.dp))
            Text(
                text = "Peekly",
                style = TextStyle(
                    color = skyHeadFg,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                ),
                modifier = GlanceModifier.defaultWeight()
            )
            Box(
                modifier = GlanceModifier
                    .size(28.dp)
                    .cornerRadius(14.dp)
                    .background(skyHeadBtnBg)
                    .clickable(actionStartActivity(quickAddIntent)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+",
                    style = TextStyle(
                        color = skyHeadFg,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            Spacer(modifier = GlanceModifier.width(6.dp))
            Box(
                modifier = GlanceModifier
                    .size(28.dp)
                    .cornerRadius(14.dp)
                    .background(skyHeadBtnBg)
                    .clickable(actionStartActivity(voiceIntent)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Mic",
                    style = TextStyle(
                        color = skyHeadFg,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {

        // Top Zone: 7-Day selectable visual density strip
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            model.days.forEach { day ->
                val isSelected = day.offset == selectedOffset
                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .cornerRadius(10.dp)
                        .background(if (isSelected) pillSelectedBg else ColorProvider(Color.Transparent, Color.Transparent))
                        .padding(vertical = 5.dp, horizontal = 2.dp)
                        .clickable(
                            actionRunCallback<SelectWidgetDayAction>(
                                actionParametersOf(PeeklyWidgetKeys.DayOffsetParam to day.offset)
                            )
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = day.dayLetter,
                        style = TextStyle(
                            color = if (isSelected) accentBlue else textSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                    Text(
                        text = day.dayNumber,
                        style = TextStyle(
                            color = if (isSelected) accentBlue else textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = GlanceModifier.height(4.dp))
                    if (day.barColors.isEmpty()) {
                        Box(
                            modifier = GlanceModifier
                                .width(18.dp)
                                .height(4.dp)
                                .cornerRadius(2.dp)
                                .background(dividerColor)
                        ) {}
                    } else {
                        day.barColors.forEachIndexed { idx, argb ->
                            Box(
                                modifier = GlanceModifier
                                    .width(20.dp)
                                    .height(if (idx == 0) 7.dp else 5.dp)
                                    .cornerRadius(3.dp)
                                    .background(Color(argb))
                            ) {}
                            if (idx < day.barColors.lastIndex) {
                                Spacer(modifier = GlanceModifier.height(2.dp))
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(dividerColor)
        ) {}
        Spacer(modifier = GlanceModifier.height(8.dp))

        // Bottom Zone: Selected day agenda list
        Text(
            text = if (selectedDay.offset == 0) "Today" else selectedDay.date.format(dayTitleFormatter),
            style = TextStyle(
                color = textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Spacer(modifier = GlanceModifier.height(6.dp))

        if (selectedDay.instances.isEmpty()) {
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .cornerRadius(10.dp)
                    .background(rowBg)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "Open day",
                    style = TextStyle(color = textSecondary, fontSize = 12.sp)
                )
            }
        } else {
            LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                items(selectedDay.instances) { inst ->
                    val dotColor = Color(model.categoriesById[inst.item.categoryId] ?: 0xFF8E8E93L)
                    val openItemIntent = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        putExtra(MainActivity.EXTRA_OPEN_ITEM_ID, inst.item.id)
                    }

                    Column(modifier = GlanceModifier.fillMaxWidth()) {
                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .cornerRadius(11.dp)
                                .background(rowBg)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = GlanceModifier
                                    .size(7.dp)
                                    .cornerRadius(4.dp)
                                    .background(dotColor)
                            ) {}
                            Spacer(modifier = GlanceModifier.width(8.dp))
                            Text(
                                text = inst.item.title,
                                style = TextStyle(
                                    color = if (inst.isCompleted) textSecondary else textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    textDecoration = if (inst.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                maxLines = 1,
                                modifier = GlanceModifier
                                    .defaultWeight()
                                    .clickable(actionStartActivity(openItemIntent))
                            )
                            val timeText = inst.startTime?.format(timeFormatter)
                            if (timeText != null) {
                                Spacer(modifier = GlanceModifier.width(6.dp))
                                Text(
                                    text = timeText,
                                    style = TextStyle(
                                        color = textSecondary,
                                        fontSize = 11.sp
                                    )
                                )
                            }
                            if (inst.item.type == PlanItemType.TASK) {
                                Spacer(modifier = GlanceModifier.width(8.dp))
                                Box(
                                    modifier = GlanceModifier
                                        .size(18.dp)
                                        .cornerRadius(9.dp)
                                        .background(
                                            if (inst.isCompleted) ColorProvider(dotColor, dotColor) else checkBorderBg
                                        )
                                        .clickable(
                                            actionRunCallback<ToggleWidgetTaskAction>(
                                                actionParametersOf(
                                                    PeeklyWidgetKeys.ItemIdParam to inst.item.id,
                                                    PeeklyWidgetKeys.IsRecurringParam to inst.isRecurringInstance,
                                                    PeeklyWidgetKeys.OccurrenceDateParam to inst.occurrenceDate.toString(),
                                                    PeeklyWidgetKeys.NextCompletedParam to !inst.isCompleted
                                                )
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!inst.isCompleted) {
                                        Box(
                                            modifier = GlanceModifier
                                                .size(14.dp)
                                                .cornerRadius(7.dp)
                                                .background(rowBg)
                                        ) {}
                                    } else {
                                        Text(
                                            text = "\u2713",
                                            style = TextStyle(
                                                color = ColorProvider(Color.White, Color.White),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = GlanceModifier.height(5.dp))
                    }
                }
            }
        }
        }
    }
}
