package com.peekly.app.domain

import com.peekly.app.domain.model.Category
import com.peekly.app.domain.model.Priority
import com.peekly.app.domain.voice.OfflineRuleVoiceParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class OfflineRuleVoiceParserTest {

    private val today = LocalDate.of(2026, 12, 26) // Saturday
    private val categories = listOf(
        Category(1, "Academics", 0xFF5856D6, "school"),
        Category(2, "Extracurriculars / Orgs", 0xFF30B0C7, "groups"),
        Category(3, "Personal Dev", 0xFF34C759, "trending_up"),
        Category(4, "Hobbies", 0xFFFF2D55, "palette"),
        Category(5, "Errands", 0xFFFF9500, "shopping_bag"),
        Category(6, "Misc", 0xFF8E8E93, "category")
    )

    @Test
    fun `parses date time duration priority and category`() {
        val result = OfflineRuleVoiceParser.parse(
            "Remind me to study algorithms tomorrow at 2:30 pm for 2 hours urgent",
            categories,
            today
        )

        assertEquals(1, result.size)
        val item = result.first()
        assertEquals(today.plusDays(1), item.suggestedDate)
        assertEquals(LocalTime.of(14, 30), item.suggestedStartTime)
        assertEquals(120, item.suggestedDurationMinutes)
        assertEquals(Priority.URGENT, item.suggestedPriority)
        assertEquals(1L, item.suggestedCategoryId) // Academics
        assertTrue(item.title.lowercase().contains("study algorithms"))
    }

    @Test
    fun `splits multiple tasks and leaves undated ones in backlog`() {
        val result = OfflineRuleVoiceParser.parse(
            "add buy groceries and also prepare org slides Monday morning",
            categories,
            today
        )

        assertEquals(2, result.size)

        val groceries = result[0]
        assertNull(groceries.suggestedDate)
        assertEquals(5L, groceries.suggestedCategoryId) // Errands

        val slides = result[1]
        assertEquals(LocalDate.of(2026, 12, 28), slides.suggestedDate) // next Monday
        assertEquals(LocalTime.of(9, 0), slides.suggestedStartTime)
        assertEquals(2L, slides.suggestedCategoryId) // Orgs
    }
}
