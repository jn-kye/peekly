package com.peekly.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.peekly.app.data.local.dao.CategoryDao
import com.peekly.app.data.local.dao.GoalDao
import com.peekly.app.data.local.dao.ItemOccurrenceDao
import com.peekly.app.data.local.dao.PlanItemDao
import com.peekly.app.data.local.dao.SubtaskDao
import com.peekly.app.data.local.entity.CategoryEntity
import com.peekly.app.data.local.entity.GoalEntity
import com.peekly.app.data.local.entity.ItemOccurrenceEntity
import com.peekly.app.data.local.entity.PlanItemEntity
import com.peekly.app.data.local.entity.SubtaskEntity

@Database(
    entities = [
        CategoryEntity::class,
        GoalEntity::class,
        PlanItemEntity::class,
        SubtaskEntity::class,
        ItemOccurrenceEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class PeeklyDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun goalDao(): GoalDao
    abstract fun planItemDao(): PlanItemDao
    abstract fun subtaskDao(): SubtaskDao
    abstract fun itemOccurrenceDao(): ItemOccurrenceDao

    companion object {
        const val DATABASE_NAME = "peekly.db"

        fun defaultCategories(): List<CategoryEntity> = listOf(
            CategoryEntity(
                name = "Academics",
                colorArgb = 0xFF5856D6,
                iconKey = "school",
                sortOrder = 0,
                isDefault = true
            ),
            CategoryEntity(
                name = "Extracurriculars / Orgs",
                colorArgb = 0xFF30B0C7,
                iconKey = "groups",
                sortOrder = 1,
                isDefault = true
            ),
            CategoryEntity(
                name = "Personal Dev",
                colorArgb = 0xFF34C759,
                iconKey = "trending_up",
                sortOrder = 2,
                isDefault = true
            ),
            CategoryEntity(
                name = "Hobbies",
                colorArgb = 0xFFFF2D55,
                iconKey = "palette",
                sortOrder = 3,
                isDefault = true
            ),
            CategoryEntity(
                name = "Errands",
                colorArgb = 0xFFFF9500,
                iconKey = "shopping_bag",
                sortOrder = 4,
                isDefault = true
            ),
            CategoryEntity(
                name = "Misc",
                colorArgb = 0xFF8E8E93,
                iconKey = "category",
                sortOrder = 5,
                isDefault = true
            )
        )

        fun seedCallback(): Callback = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                defaultCategories().forEach { category ->
                    db.execSQL(
                        """
                        INSERT INTO categories (name, colorArgb, iconKey, sortOrder, isDefault)
                        VALUES (?, ?, ?, ?, ?)
                        """.trimIndent(),
                        arrayOf<Any>(
                            category.name,
                            category.colorArgb,
                            category.iconKey,
                            category.sortOrder,
                            if (category.isDefault) 1 else 0
                        )
                    )
                }
            }
        }
    }
}
