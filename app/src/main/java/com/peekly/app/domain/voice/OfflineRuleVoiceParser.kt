package com.peekly.app.domain.voice

import com.peekly.app.domain.model.Category
import com.peekly.app.domain.model.Priority
import com.peekly.app.domain.repository.VoiceScheduleSuggestion
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/**
 * Deterministic on-device natural-language parser used whenever no Gemini API key
 * is configured or the device is offline, so quick voice capture never breaks.
 */
object OfflineRuleVoiceParser {

    private val splitRegex = Regex("""\s+(?:and also|also)\s+|\s*;\s*""", RegexOption.IGNORE_CASE)
    private val leadInRegex = Regex(
        """^(?:please\s+)?(?:remind me to|i need to|don'?t forget to|schedule|add|create|put)\s+""",
        RegexOption.IGNORE_CASE
    )
    private val timeRegex = Regex(
        """\b(?:at\s+)?(\d{1,2})(?::(\d{2}))?\s*(am|pm)?\b""",
        RegexOption.IGNORE_CASE
    )
    private val durationHoursRegex = Regex(
        """\bfor\s+(\d+(?:\.\d+)?)\s*(?:hours?|hrs?|h)\b""",
        RegexOption.IGNORE_CASE
    )
    private val durationMinsRegex = Regex(
        """\bfor\s+(\d+)\s*(?:minutes?|mins?|m)\b""",
        RegexOption.IGNORE_CASE
    )

    private val weekdayMap = mapOf(
        "monday" to DayOfWeek.MONDAY,
        "tuesday" to DayOfWeek.TUESDAY,
        "wednesday" to DayOfWeek.WEDNESDAY,
        "thursday" to DayOfWeek.THURSDAY,
        "friday" to DayOfWeek.FRIDAY,
        "saturday" to DayOfWeek.SATURDAY,
        "sunday" to DayOfWeek.SUNDAY
    )

    fun parse(
        transcript: String,
        categories: List<Category>,
        today: LocalDate
    ): List<VoiceScheduleSuggestion> {
        val cleaned = transcript.trim()
        if (cleaned.isEmpty()) return emptyList()

        return cleaned.split(splitRegex)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { clause -> parseClause(clause, categories, today) }
    }

    private fun parseClause(
        rawClause: String,
        categories: List<Category>,
        today: LocalDate
    ): VoiceScheduleSuggestion {
        var working = rawClause.replace(leadInRegex, "").trim()
        val lower = working.lowercase()

        // Priority
        val priority = when {
            Regex("""\b(urgent|asap|critical)\b""").containsMatchIn(lower) -> Priority.URGENT
            Regex("""\b(important|high priority)\b""").containsMatchIn(lower) -> Priority.HIGH
            Regex("""\b(low priority|whenever|someday)\b""").containsMatchIn(lower) -> Priority.LOW
            else -> Priority.MEDIUM
        }

        // Date
        var suggestedDate: LocalDate? = null
        when {
            Regex("""\btomorrow\b""").containsMatchIn(lower) -> {
                suggestedDate = today.plusDays(1)
                working = working.replace(Regex("""\b(?:on\s+)?tomorrow\b""", RegexOption.IGNORE_CASE), "")
            }
            Regex("""\b(?:today|tonight)\b""").containsMatchIn(lower) -> {
                suggestedDate = today
                working = working.replace(Regex("""\b(?:today)\b""", RegexOption.IGNORE_CASE), "")
            }
            else -> {
                for ((name, dow) in weekdayMap) {
                    val nextMatch = Regex("""\b(?:on\s+)?next\s+$name\b""", RegexOption.IGNORE_CASE)
                    val plainMatch = Regex("""\b(?:on\s+)?$name\b""", RegexOption.IGNORE_CASE)
                    if (nextMatch.containsMatchIn(lower)) {
                        suggestedDate = today.with(TemporalAdjusters.next(dow)).plusWeeks(1)
                        working = working.replace(nextMatch, "")
                        break
                    } else if (plainMatch.containsMatchIn(lower)) {
                        suggestedDate = today.with(TemporalAdjusters.nextOrSame(dow))
                        working = working.replace(plainMatch, "")
                        break
                    }
                }
            }
        }

        // Duration
        var durationMinutes: Int? = null
        durationHoursRegex.find(working)?.let { match ->
            val hours = match.groupValues[1].toDoubleOrNull()
            if (hours != null) {
                durationMinutes = (hours * 60).toInt().coerceIn(15, 480)
                working = working.replace(match.value, "")
            }
        }
        if (durationMinutes == null) {
            durationMinsRegex.find(working)?.let { match ->
                val mins = match.groupValues[1].toIntOrNull()
                if (mins != null) {
                    durationMinutes = mins.coerceIn(15, 480)
                    working = working.replace(match.value, "")
                }
            }
        }

        // Start time
        var suggestedTime: LocalTime? = null
        val timeMatch = timeRegex.findAll(working).firstOrNull { match ->
            val hour = match.groupValues[1].toIntOrNull() ?: return@firstOrNull false
            val hasAmPm = match.groupValues[3].isNotEmpty()
            val hasColon = match.groupValues[2].isNotEmpty()
            val hasAt = match.value.lowercase().startsWith("at ")
            (hasAmPm || hasColon || hasAt) && hour in 0..23
        }
        if (timeMatch != null) {
            var hour = timeMatch.groupValues[1].toInt()
            val minute = timeMatch.groupValues[2].toIntOrNull() ?: 0
            val amPm = timeMatch.groupValues[3].lowercase()
            if (amPm == "pm" && hour in 1..11) hour += 12
            if (amPm == "am" && hour == 12) hour = 0
            if (hour in 0..23 && minute in 0..59) {
                suggestedTime = LocalTime.of(hour, minute)
                working = working.replace(timeMatch.value, "")
                if (suggestedDate == null) suggestedDate = today
            }
        } else {
            when {
                Regex("""\bmorning\b""").containsMatchIn(lower) -> {
                    suggestedTime = LocalTime.of(9, 0)
                    working = working.replace(Regex("""\b(?:in the\s+)?morning\b""", RegexOption.IGNORE_CASE), "")
                }
                Regex("""\bafternoon\b""").containsMatchIn(lower) -> {
                    suggestedTime = LocalTime.of(14, 0)
                    working = working.replace(Regex("""\b(?:in the\s+)?afternoon\b""", RegexOption.IGNORE_CASE), "")
                }
                Regex("""\bevening\b""").containsMatchIn(lower) -> {
                    suggestedTime = LocalTime.of(18, 30)
                    working = working.replace(Regex("""\b(?:in the\s+)?evening\b""", RegexOption.IGNORE_CASE), "")
                }
                Regex("""\btonight\b""").containsMatchIn(lower) -> {
                    suggestedTime = LocalTime.of(20, 0)
                    working = working.replace(Regex("""\btonight\b""", RegexOption.IGNORE_CASE), "")
                }
            }
        }

        if (suggestedTime != null && suggestedDate == null) {
            suggestedDate = today
        }
        if (suggestedTime != null && durationMinutes == null) {
            durationMinutes = 60
        }

        // Remove priority keywords & extra punctuation from final title
        val title = working
            .replace(Regex("""\b(?:urgent|asap|high priority|low priority|important)\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
            .trim(',', '.', '-', ';')
            .ifBlank { rawClause.trim() }
            .replaceFirstChar { it.uppercase() }

        val categoryId = inferCategoryId(lower, categories)

        return VoiceScheduleSuggestion(
            title = title,
            suggestedCategoryId = categoryId,
            suggestedPriority = priority,
            suggestedDate = suggestedDate,
            suggestedStartTime = suggestedTime,
            suggestedDurationMinutes = durationMinutes,
            deadline = null,
            confidenceNotes = "Offline"
        )
    }

    private fun inferCategoryId(lower: String, categories: List<Category>): Long? {
        if (categories.isEmpty()) return null

        val matchers = listOf(
            "academics" to listOf("study", "exam", "lab", "lecture", "homework", "assignment", "paper", "thesis", "quiz", "class", "calculus", "algorithms"),
            "org" to listOf("org", "club", "meeting", "committee", "sync", "event", "officer", "slides", "presentation"),
            "personal" to listOf("gym", "run", "workout", "read", "book", "journal", "meditate", "practice", "learn", "course"),
            "hobbi" to listOf("sketch", "paint", "draw", "guitar", "music", "game", "bake", "cook", "photo", "craft"),
            "errand" to listOf("buy", "grocer", "pick up", "laundry", "clean", "bank", "pay", "fix", "mail", "ship", "doctor", "dentist")
        )

        for ((nameKey, keywords) in matchers) {
            if (keywords.any { lower.contains(it) }) {
                categories.firstOrNull { it.name.lowercase().contains(nameKey) }?.let { return it.id }
            }
        }
        return categories.lastOrNull()?.id ?: categories.first().id
    }
}
