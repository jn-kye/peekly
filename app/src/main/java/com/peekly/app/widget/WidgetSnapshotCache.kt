package com.peekly.app.widget

import androidx.glance.GlanceId
import com.peekly.app.domain.model.ScheduledInstance
import kotlinx.coroutines.sync.Mutex
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

internal data class WidgetDaySummary(
    val offset: Int,
    val date: LocalDate,
    val dayLetter: String,
    val dayNumber: String,
    val barColors: List<Long>,
    val instances: List<ScheduledInstance>
)

internal data class WidgetUiModel(
    val days: List<WidgetDaySummary>,
    val categoriesById: Map<Long, Long>
)

/**
 * In-memory snapshot cache & rapid-tap coalescer for the Glance widget.
 * Keeps day-switching instant (0ms Room overhead) while invalidating cleanly
 * on any DB mutation or midnight date rollover.
 */
internal object WidgetSnapshotCache {
    @Volatile
    private var cachedDate: LocalDate? = null

    @Volatile
    private var cachedModel: WidgetUiModel? = null

    private val pendingDayOffsets = ConcurrentHashMap<GlanceId, Int>()
    val daySwitchMutex = Mutex()

    fun getFresh(today: LocalDate): WidgetUiModel? =
        if (cachedDate == today) cachedModel else null

    fun put(today: LocalDate, model: WidgetUiModel) {
        cachedDate = today
        cachedModel = model
    }

    fun invalidate() {
        cachedDate = null
        cachedModel = null
    }

    fun recordPendingDay(glanceId: GlanceId, offset: Int) {
        pendingDayOffsets[glanceId] = offset
    }

    fun latestPendingDay(glanceId: GlanceId): Int? = pendingDayOffsets[glanceId]
}
