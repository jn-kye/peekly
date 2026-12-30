package com.peekly.app.voice

import com.peekly.app.data.preferences.UserPreferencesRepository
import com.peekly.app.domain.model.Category
import com.peekly.app.domain.model.Priority
import com.peekly.app.domain.repository.ExternalCalendarSource
import com.peekly.app.domain.repository.LlmClient
import com.peekly.app.domain.repository.PlanRepository
import com.peekly.app.domain.repository.VoiceScheduleSuggestion
import com.peekly.app.domain.repository.VoiceSchedulingEngine
import com.peekly.app.domain.voice.FreeSlotCalculator
import com.peekly.app.domain.voice.OfflineRuleVoiceParser
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HybridVoiceSchedulingEngine @Inject constructor(
    private val llmClient: LlmClient,
    private val prefsRepo: UserPreferencesRepository,
    private val planRepo: PlanRepository,
    private val externalCalendarSource: ExternalCalendarSource
) : VoiceSchedulingEngine {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun parseTranscript(
        transcript: String,
        categories: List<Category>,
        today: LocalDate
    ): Result<List<VoiceScheduleSuggestion>> {
        val trimmed = transcript.trim()
        if (trimmed.isEmpty()) return Result.success(emptyList())

        val prefs = prefsRepo.preferences.first()
        if (!prefs.hasGeminiApiKey) {
            return Result.success(OfflineRuleVoiceParser.parse(trimmed, categories, today))
        }

        val endDate = today.plusDays(6)
        val instances = runCatching { planRepo.observeSchedule(today, endDate).first() }
            .getOrDefault(emptyList())
        val external = if (prefs.calendarOverlayEnabled && prefs.selectedCalendarIds.isNotEmpty()) {
            runCatching {
                externalCalendarSource.getEvents(
                    calendarIds = prefs.selectedCalendarIds,
                    startDateTime = today.atStartOfDay(),
                    endDateTime = endDate.plusDays(1).atStartOfDay()
                )
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val freeWindows = FreeSlotCalculator.computeFreeWindows(
            startDate = today,
            daysCount = 7,
            instances = instances,
            externalEvents = external
        )

        val categoryGuide = categories.joinToString("\n") { "${it.id}: ${it.name}" }
        val systemPrompt = "You organize spoken tasks into a personal planner. Return JSON matching the schema. Keep titles short and clear. Leave date/startTime null if the task belongs in an unscheduled backlog."
        val userPrompt = buildString {
            appendLine("Today: $today (${today.dayOfWeek})")
            appendLine("Categories:")
            appendLine(categoryGuide)
            appendLine("Open windows next 7 days:")
            appendLine(FreeSlotCalculator.formatForPrompt(freeWindows))
            appendLine("Request: $trimmed")
        }

        val geminiResult = llmClient.generateStructuredJson(systemPrompt, userPrompt, SCHEMA)
        val parsed = geminiResult.getOrNull()?.let { decodeSuggestions(it, categories) }

        return if (!parsed.isNullOrEmpty()) {
            Result.success(parsed)
        } else {
            Result.success(OfflineRuleVoiceParser.parse(trimmed, categories, today))
        }
    }

    private fun decodeSuggestions(
        rawJson: String,
        categories: List<Category>
    ): List<VoiceScheduleSuggestion> = runCatching {
        val validIds = categories.map { it.id }.toSet()
        val tasks = json.parseToJsonElement(rawJson).jsonObject["tasks"]?.jsonArray
            ?: return emptyList()

        tasks.mapNotNull { el ->
            val obj = el.jsonObject
            val title = obj["title"]?.jsonPrimitive?.contentOrNull?.trim()
                ?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val catId = obj["categoryId"]?.jsonPrimitive?.longOrNull
                ?.takeIf { it in validIds } ?: categories.firstOrNull()?.id
            val priority = obj["priority"]?.jsonPrimitive?.contentOrNull
                ?.let { runCatching { Priority.valueOf(it.uppercase()) }.getOrNull() }
                ?: Priority.MEDIUM
            val date = obj["date"]?.jsonPrimitive?.contentOrNull
                ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val startTime = obj["startTime"]?.jsonPrimitive?.contentOrNull
                ?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
            val duration = obj["durationMinutes"]?.jsonPrimitive?.intOrNull
                ?.coerceIn(15, 480)
            val deadline = obj["deadline"]?.jsonPrimitive?.contentOrNull
                ?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }

            VoiceScheduleSuggestion(
                title = title,
                suggestedCategoryId = catId,
                suggestedPriority = priority,
                suggestedDate = date,
                suggestedStartTime = startTime,
                suggestedDurationMinutes = duration ?: if (startTime != null) 60 else null,
                deadline = deadline,
                confidenceNotes = "Gemini"
            )
        }
    }.getOrDefault(emptyList())

    private companion object {
        const val SCHEMA = """
        {
          "type": "OBJECT",
          "properties": {
            "tasks": {
              "type": "ARRAY",
              "items": {
                "type": "OBJECT",
                "properties": {
                  "title": { "type": "STRING" },
                  "categoryId": { "type": "INTEGER" },
                  "priority": { "type": "STRING", "enum": ["LOW", "MEDIUM", "HIGH", "URGENT"] },
                  "date": { "type": "STRING", "nullable": true },
                  "startTime": { "type": "STRING", "nullable": true },
                  "durationMinutes": { "type": "INTEGER", "nullable": true },
                  "deadline": { "type": "STRING", "nullable": true }
                },
                "required": ["title", "priority"]
              }
            }
          },
          "required": ["tasks"]
        }
        """
    }
}
