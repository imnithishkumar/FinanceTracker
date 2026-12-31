// app/src/main/java/com/nerdants/financetracker/data/local/dao/Daos.kt   (NEW)
package com.nerdants.financetracker.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.nerdants.financetracker.data.local.entity.ContactEntity
import com.nerdants.financetracker.data.local.entity.HabitCompletionEntity
import com.nerdants.financetracker.data.local.entity.HabitEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactDao {
    @Query("SELECT * FROM contacts WHERE ownerUid = :uid ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(uid: String): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts WHERE ownerUid = :uid AND id = :id")
    fun observe(uid: String, id: String): Flow<ContactEntity?>

    @Query("SELECT * FROM contacts WHERE ownerUid = :uid AND id = :id")
    suspend fun get(uid: String, id: String): ContactEntity?

    @Query("SELECT * FROM contacts WHERE ownerUid = :uid AND phoneKey = :phoneKey AND id != :excludeId LIMIT 1")
    suspend fun findByPhoneKey(uid: String, phoneKey: String, excludeId: String): ContactEntity?

    @Query("SELECT * FROM contacts WHERE ownerUid = :uid AND name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByName(uid: String, name: String): ContactEntity?

    @Query("SELECT * FROM contacts WHERE ownerUid = :uid AND deviceLookupKey IS NOT NULL")
    suspend fun deviceLinked(uid: String): List<ContactEntity>

    @Upsert
    suspend fun upsert(contact: ContactEntity)

    @Query("DELETE FROM contacts WHERE ownerUid = :uid AND id = :id")
    suspend fun delete(uid: String, id: String): Int

    @Query("UPDATE contacts SET deviceMissing = :missing, updatedAt = :now WHERE ownerUid = :uid AND id = :id")
    suspend fun setDeviceMissing(uid: String, id: String, missing: Boolean, now: Long): Int
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits WHERE ownerUid = :uid ORDER BY sortOrder ASC, createdEpochDay ASC, name COLLATE NOCASE ASC")
    fun observeHabits(uid: String): Flow<List<HabitEntity>>

    @Query(
        "SELECT c.* FROM habit_completions c INNER JOIN habits h ON h.id = c.habitId WHERE h.ownerUid = :uid"
    )
    fun observeCompletions(uid: String): Flow<List<HabitCompletionEntity>>

    @Query("SELECT * FROM habits WHERE ownerUid = :uid ORDER BY sortOrder ASC, createdEpochDay ASC")
    suspend fun getAll(uid: String): List<HabitEntity>

    @Query("SELECT * FROM habits WHERE ownerUid = :uid AND id = :id")
    suspend fun get(uid: String, id: String): HabitEntity?

    @Query("SELECT epochDay FROM habit_completions WHERE habitId = :habitId")
    suspend fun completedDays(habitId: String): List<Long>

    @Upsert
    suspend fun upsert(habit: HabitEntity)

    @Query("DELETE FROM habits WHERE ownerUid = :uid AND id = :id")
    suspend fun delete(uid: String, id: String): Int

    /** Returns the new row id, or -1 when the day was already ticked (IGNORE). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCompletion(completion: HabitCompletionEntity): Long

    @Query("DELETE FROM habit_completions WHERE habitId = :habitId AND epochDay = :epochDay")
    suspend fun deleteCompletion(habitId: String, epochDay: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertHabitsIfAbsent(habits: List<HabitEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCompletionsIfAbsent(completions: List<HabitCompletionEntity>): List<Long>
}
