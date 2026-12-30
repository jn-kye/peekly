package com.peekly.app.domain

import com.peekly.app.domain.weekly.TimeBlockSpan
import com.peekly.app.domain.weekly.TimelineSnapCalculator
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class TimelineSnapCalculatorTest {

    @Test
    fun `yOffsetToSnappedTime snaps to 15 minute intervals and clamps bounds`() {
        val hourHeight = 60f // 1 px per minute

        assertEquals(
            LocalTime.of(6, 0),
            TimelineSnapCalculator.yOffsetToSnappedTime(-50f, hourHeight, startHour = 6, snapMinutes = 15)
        )
        assertEquals(
            LocalTime.of(9, 15),
            TimelineSnapCalculator.yOffsetToSnappedTime(194f, hourHeight, startHour = 6, snapMinutes = 15)
        )
        assertEquals(
            LocalTime.of(9, 30),
            TimelineSnapCalculator.yOffsetToSnappedTime(208f, hourHeight, startHour = 6, snapMinutes = 15)
        )
        assertEquals(
            LocalTime.of(23, 45),
            TimelineSnapCalculator.yOffsetToSnappedTime(2000f, hourHeight, startHour = 6, snapMinutes = 15)
        )
    }

    @Test
    fun `yOffsetToSnappedTime supports 30 minute snap increment`() {
        val hourHeight = 100f
        // 2 hours + 20 minutes from 6:00 => 8:20 => snaps to 8:30
        val y = (2f + 20f / 60f) * hourHeight
        assertEquals(
            LocalTime.of(8, 30),
            TimelineSnapCalculator.yOffsetToSnappedTime(y, hourHeight, startHour = 6, snapMinutes = 30)
        )
    }

    @Test
    fun `timeToYOffset matches start hour origin`() {
        assertEquals(0f, TimelineSnapCalculator.timeToYOffset(LocalTime.of(6, 0), 56f, 6), 0.01f)
        assertEquals(168f, TimelineSnapCalculator.timeToYOffset(LocalTime.of(9, 0), 56f, 6), 0.01f)
        assertEquals(196f, TimelineSnapCalculator.timeToYOffset(LocalTime.of(9, 30), 56f, 6), 0.01f)
    }

    @Test
    fun `xOffsetToDay clamps to first and last visible day`() {
        val days = listOf(
            LocalDate.of(2026, 12, 26),
            LocalDate.of(2026, 12, 27),
            LocalDate.of(2026, 12, 28)
        )
        assertEquals(days[0], TimelineSnapCalculator.xOffsetToDay(-20f, 100f, days))
        assertEquals(days[0], TimelineSnapCalculator.xOffsetToDay(40f, 100f, days))
        assertEquals(days[1], TimelineSnapCalculator.xOffsetToDay(125f, 100f, days))
        assertEquals(days[2], TimelineSnapCalculator.xOffsetToDay(290f, 100f, days))
        assertEquals(days[2], TimelineSnapCalculator.xOffsetToDay(500f, 100f, days))
    }

    @Test
    fun `snapDurationDelta enforces snap and min max bounds`() {
        val hourHeight = 60f
        assertEquals(90, TimelineSnapCalculator.snapDurationDelta(60, 28f, hourHeight))
        assertEquals(30, TimelineSnapCalculator.snapDurationDelta(60, -100f, hourHeight))
        assertEquals(480, TimelineSnapCalculator.snapDurationDelta(120, 600f, hourHeight))
    }

    @Test
    fun `computeOverlapLayout separates overlapping clusters cleanly`() {
        val spans = listOf(
            TimeBlockSpan("a", 540, 600), // 09:00 - 10:00 (alone)
            TimeBlockSpan("b", 660, 750), // 11:00 - 12:30 (overlaps c)
            TimeBlockSpan("c", 690, 780), // 11:30 - 13:00 (overlaps b and d)
            TimeBlockSpan("d", 750, 810)  // 12:30 - 13:30 (reuses b's column!)
        )

        val layout = TimelineSnapCalculator.computeOverlapLayout(spans)

        assertEquals(0, layout["a"]?.columnIndex)
        assertEquals(1, layout["a"]?.totalColumns)

        assertEquals(0, layout["b"]?.columnIndex)
        assertEquals(2, layout["b"]?.totalColumns)

        assertEquals(1, layout["c"]?.columnIndex)
        assertEquals(2, layout["c"]?.totalColumns)

        // d starts right when b ends (750), so it cleanly reuses column 0
        assertEquals(0, layout["d"]?.columnIndex)
        assertEquals(2, layout["d"]?.totalColumns)
    }

    @Test
    fun `computeOverlapLayout handles 3 simultaneous blocks`() {
        val spans = listOf(
            TimeBlockSpan("x", 600, 720),
            TimeBlockSpan("y", 615, 705),
            TimeBlockSpan("z", 630, 690)
        )
        val layout = TimelineSnapCalculator.computeOverlapLayout(spans)
        assertEquals(3, layout["x"]?.totalColumns)
        assertEquals(3, layout["y"]?.totalColumns)
        assertEquals(3, layout["z"]?.totalColumns)
        assertEquals(setOf(0, 1, 2), layout.values.map { it.columnIndex }.toSet())
    }
}
