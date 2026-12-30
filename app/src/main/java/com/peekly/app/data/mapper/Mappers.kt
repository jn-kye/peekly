package com.peekly.app.data.mapper

import com.peekly.app.data.local.dao.GoalProgressRow
import com.peekly.app.data.local.entity.CategoryEntity
import com.peekly.app.data.local.entity.GoalEntity
import com.peekly.app.data.local.entity.ItemOccurrenceEntity
import com.peekly.app.data.local.entity.PlanItemEntity
import com.peekly.app.data.local.entity.SubtaskEntity
import com.peekly.app.domain.model.Category
import com.peekly.app.domain.model.Goal
import com.peekly.app.domain.model.GoalWithProgress
import com.peekly.app.domain.model.ItemOccurrence
import com.peekly.app.domain.model.PlanItem
import com.peekly.app.domain.model.Subtask

fun CategoryEntity.toDomain(): Category = Category(
    id = id,
    name = name,
    colorArgb = colorArgb,
    iconKey = iconKey,
    sortOrder = sortOrder,
    isDefault = isDefault
)

fun Category.toEntity(): CategoryEntity = CategoryEntity(
    id = id,
    name = name,
    colorArgb = colorArgb,
    iconKey = iconKey,
    sortOrder = sortOrder,
    isDefault = isDefault
)

fun GoalEntity.toDomain(): Goal = Goal(
    id = id,
    title = title,
    description = description,
    categoryId = categoryId,
    targetDate = targetDate,
    isArchived = isArchived,
    createdAt = createdAt
)

fun Goal.toEntity(): GoalEntity = GoalEntity(
    id = id,
    title = title,
    description = description,
    categoryId = categoryId,
    targetDate = targetDate,
    isArchived = isArchived,
    createdAt = createdAt
)

fun GoalProgressRow.toDomain(): GoalWithProgress = GoalWithProgress(
    goal = goal.toDomain(),
    totalTasks = totalTasks,
    completedTasks = completedTasks
)

fun SubtaskEntity.toDomain(): Subtask = Subtask(
    id = id,
    parentItemId = parentItemId,
    title = title,
    isCompleted = isCompleted,
    sortOrder = sortOrder
)

fun Subtask.toEntity(): SubtaskEntity = SubtaskEntity(
    id = id,
    parentItemId = parentItemId,
    title = title,
    isCompleted = isCompleted,
    sortOrder = sortOrder
)

fun PlanItemEntity.toDomain(subtasks: List<Subtask> = emptyList()): PlanItem = PlanItem(
    id = id,
    type = type,
    title = title,
    notes = notes,
    categoryId = categoryId,
    goalId = goalId,
    priority = priority,
    scheduledDate = scheduledDate,
    startTime = startTime,
    durationMinutes = durationMinutes,
    deadline = deadline,
    isCompleted = isCompleted,
    completedAt = completedAt,
    recurrenceRule = recurrenceRule,
    reminderOffsetMinutes = reminderOffsetMinutes,
    createdAt = createdAt,
    updatedAt = updatedAt,
    subtasks = subtasks
)

fun PlanItem.toEntity(): PlanItemEntity = PlanItemEntity(
    id = id,
    type = type,
    title = title,
    notes = notes,
    categoryId = categoryId,
    goalId = goalId,
    priority = priority,
    scheduledDate = scheduledDate,
    startTime = startTime,
    durationMinutes = durationMinutes,
    deadline = deadline,
    isCompleted = isCompleted,
    completedAt = completedAt,
    recurrenceRule = recurrenceRule,
    reminderOffsetMinutes = reminderOffsetMinutes,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun ItemOccurrenceEntity.toDomain(): ItemOccurrence = ItemOccurrence(
    id = id,
    masterItemId = masterItemId,
    originalDate = originalDate,
    overrideDate = overrideDate,
    overrideStartTime = overrideStartTime,
    overrideDurationMinutes = overrideDurationMinutes,
    isCompleted = isCompleted,
    isSkipped = isSkipped
)

fun ItemOccurrence.toEntity(): ItemOccurrenceEntity = ItemOccurrenceEntity(
    id = id,
    masterItemId = masterItemId,
    originalDate = originalDate,
    overrideDate = overrideDate,
    overrideStartTime = overrideStartTime,
    overrideDurationMinutes = overrideDurationMinutes,
    isCompleted = isCompleted,
    isSkipped = isSkipped
)
