package com.peekly.app.domain.weekly

import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.floor
import kotlin.math.roundToInt

data class TimeBlockSpan(
    val id: String,
    val startMinutes: Int,
    val endMinutes: Int
)

data class OverlapPlacement(
    val id: String,
    val columnIndex: Int,
    val totalColumns: Int
)

/**
 * Pure Kotlin geometry & overlap engine for the weekly hourly timeline.
 * Keeps coordinate math, snapping, and interval partitioning cleanly testable
 * without Android or Compose runtime dependencies.
 */
object TimelineSnapCalculator {

    const val DEFAULT_START_HOUR = 6
    const val DEFAULT_END_HOUR = 24
    const val DEFAULT_SNAP_MINUTES = 15

    fun timeToYOffset(
        time: LocalTime,
        hourHeightPx: Float,
        startHour: Int = DEFAULT_START_HOUR
    ): Float {
        val minutesFromStart = (time.hour - startHour) * 60 + time.minute
        return (minutesFromStart / 60f) * hourHeightPx
    }

    fun yOffsetToSnappedTime(
        yPx: Float,
        hourHeightPx: Float,
        startHour: Int = DEFAULT_START_HOUR,
        snapMinutes: Int = DEFAULT_SNAP_MINUTES
    ): LocalTime {
        if (hourHeightPx <= 0f) return LocalTime.of(startHour.coerceIn(0, 23), 0)
        val rawMinutes = startHour * 60 + ((yPx / hourHeightPx) * 60f)
        val snapped = ((rawMinutes / snapMinutes).roundToInt()) * snapMinutes
        val minAllowed = startHour * 60
        val maxAllowed = 23 * 60 + (60 - snapMinutes).coerceAtLeast(0).coerceAtMost(45)
        val clamped = snapped.coerceIn(minAllowed, maxAllowed)
        return LocalTime.of(clamped / 60, clamped % 60)
    }

    fun xOffsetToDay(
        xPx: Float,
        columnWidthPx: Float,
        days: List<LocalDate>
    ): LocalDate {
        require(days.isNotEmpty()) { "days must not be empty" }
        if (columnWidthPx <= 0f) return days.first()
        val index = floor(xPx / columnWidthPx).toInt().coerceIn(0, days.lastIndex)
        return days[index]
    }

    fun snapDurationDelta(
        baseMinutes: Int,
        deltaYPx: Float,
        hourHeightPx: Float,
        snapMinutes: Int = DEFAULT_SNAP_MINUTES,
        minMinutes: Int = 30,
        maxMinutes: Int = 480
    ): Int {
        if (hourHeightPx <= 0f) return baseMinutes.coerceIn(minMinutes, maxMinutes)
        val rawMinutes = baseMinutes + ((deltaYPx / hourHeightPx) * 60f)
        val snapped = ((rawMinutes / snapMinutes).roundToInt()) * snapMinutes
        return snapped.coerceIn(minMinutes, maxMinutes)
    }

    /**
     * Partitions overlapping spans into connected clusters and assigns each span
     * a column index and the cluster's total column count so blocks sit side-by-side.
     */
    fun computeOverlapLayout(spans: List<TimeBlockSpan>): Map<String, OverlapPlacement> {
        if (spans.isEmpty()) return emptyMap()

        val sorted = spans.sortedWith(
            compareBy<TimeBlockSpan> { it.startMinutes }
                .thenByDescending { it.endMinutes }
                .thenBy { it.id }
        )

        val result = mutableMapOf<String, OverlapPlacement>()
        val cluster = mutableListOf<TimeBlockSpan>()
        var clusterEnd = Int.MIN_VALUE

        fun flushCluster() {
            if (cluster.isEmpty()) return
            // Greedy column assignment within this connected cluster
            val columnEndTimes = mutableListOf<Int>()
            val assignedColumns = mutableListOf<Pair<String, Int>>()

            for (span in cluster) {
                var placedCol = -1
                for (i in columnEndTimes.indices) {
                    if (columnEndTimes[i] <= span.startMinutes) {
                        placedCol = i
                        columnEndTimes[i] = span.endMinutes
                        break
                    }
                }
                if (placedCol == -1) {
                    placedCol = columnEndTimes.size
                    columnEndTimes.add(span.endMinutes)
                }
                assignedColumns.add(span.id to placedCol)
            }

            val totalColumns = columnEndTimes.size.coerceAtLeast(1)
            for ((id, col) in assignedColumns) {
                result[id] = OverlapPlacement(
                    id = id,
                    columnIndex = col,
                    totalColumns = totalColumns
                )
            }
            cluster.clear()
        }

        for (span in sorted) {
            val normalizedEnd = maxOf(span.endMinutes, span.startMinutes + 15)
            val normalized = span.copy(endMinutes = normalizedEnd)
            if (cluster.isNotEmpty() && normalized.startMinutes >= clusterEnd) {
                flushCluster()
                clusterEnd = Int.MIN_VALUE
            }
            cluster.add(normalized)
            if (normalized.endMinutes > clusterEnd) {
                clusterEnd = normalized.endMinutes
            }
        }
        flushCluster()

        return result
    }
}
