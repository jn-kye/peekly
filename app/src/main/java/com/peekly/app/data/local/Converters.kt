package com.peekly.app.data.local

import androidx.room.TypeConverter
import com.peekly.app.domain.model.PlanItemType
import com.peekly.app.domain.model.Priority
import com.peekly.app.domain.model.RecurrenceRule
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class Converters {

    private val json = Json { ignoreUnknownKeys = true }

    @TypeConverter
    fun fromLocalDate(value: LocalDate?): String? = value?.toString()

    @TypeConverter
    fun toLocalDate(value: String?): LocalDate? = value?.let { LocalDate.parse(it) }

    @TypeConverter
    fun fromLocalTime(value: LocalTime?): String? = value?.toString()

    @TypeConverter
    fun toLocalTime(value: String?): LocalTime? = value?.let { LocalTime.parse(it) }

    @TypeConverter
    fun fromLocalDateTime(value: LocalDateTime?): String? = value?.toString()

    @TypeConverter
    fun toLocalDateTime(value: String?): LocalDateTime? = value?.let { LocalDateTime.parse(it) }

    @TypeConverter
    fun fromPlanItemType(value: PlanItemType?): String? = value?.name

    @TypeConverter
    fun toPlanItemType(value: String?): PlanItemType? = value?.let { PlanItemType.valueOf(it) }

    @TypeConverter
    fun fromPriority(value: Priority?): String? = value?.name

    @TypeConverter
    fun toPriority(value: String?): Priority? = value?.let { Priority.valueOf(it) }

    @TypeConverter
    fun fromRecurrenceRule(value: RecurrenceRule?): String? =
        value?.let { json.encodeToString(it) }

    @TypeConverter
    fun toRecurrenceRule(value: String?): RecurrenceRule? =
        value?.let { json.decodeFromString<RecurrenceRule>(it) }
}
