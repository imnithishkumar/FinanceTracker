// app/src/main/java/com/nerdants/financetracker/data/local/entity/Entities.kt   (NEW)
package com.nerdants.financetracker.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Every row carries ownerUid because one phone can be used by several signed-in accounts and the
 * database is not per user. All queries filter on it.
 */
@Entity(
    tableName = "contacts",
    indices = [Index("ownerUid"), Index("phoneKey"), Index("deviceLookupKey")]
)
data class ContactEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val name: String,
    val phone: String,
    val phoneKey: String,               // last 10 digits, used to detect the same person twice
    val email: String?,
    val deviceContactId: Long?,
    val deviceLookupKey: String?,
    val source: String,                 // MANUAL or DEVICE
    val deviceMissing: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "habits", indices = [Index("ownerUid")])
data class HabitEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val name: String,
    val iconKey: String,
    val colorArgb: Int,
    val frequencyType: String,          // DAILY, WEEKLY, CUSTOM_DAYS
    val daysMask: Int,                  // bit 0 = Monday ... bit 6 = Sunday
    val timesPerWeek: Int,
    val reminderMinuteOfDay: Int?,
    val createdEpochDay: Long,
    val sortOrder: Int
)

/** One row = "this habit was done on this day". Deleting a habit deletes its rows (CASCADE). */
@Entity(
    tableName = "habit_completions",
    primaryKeys = ["habitId", "epochDay"],
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("habitId"), Index("epochDay")]
)
data class HabitCompletionEntity(
    val habitId: String,
    val epochDay: Long
)
