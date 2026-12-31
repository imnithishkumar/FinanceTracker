// app/src/main/java/com/nerdants/financetracker/data/repository/RoomRepositories.kt   (NEW)
package com.nerdants.financetracker.data.repository

import androidx.room.withTransaction
import com.nerdants.financetracker.data.local.AppDatabase
import com.nerdants.financetracker.data.local.entity.HabitCompletionEntity
import com.nerdants.financetracker.data.local.toDomain
import com.nerdants.financetracker.data.local.toEntity
import com.nerdants.financetracker.domain.model.Contact
import com.nerdants.financetracker.domain.model.Habit
import com.nerdants.financetracker.domain.repository.ContactRepository
import com.nerdants.financetracker.domain.repository.HabitRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/** [uid] is read on every call, so signing in as another user immediately shows that user's rows. */
class RoomContactRepository(private val db: AppDatabase, private val uid: () -> String) : ContactRepository {
    private val dao get() = db.contactDao()

    override fun observeContacts(): Flow<List<Contact>> = dao.observeAll(uid()).map { l -> l.map { it.toDomain() } }
    override fun observeContact(id: String): Flow<Contact?> = dao.observe(uid(), id).map { it?.toDomain() }
    override suspend fun getContact(id: String) = dao.get(uid(), id)?.toDomain()
    override suspend fun findByPhoneKey(phoneKey: String, excludeId: String) =
        dao.findByPhoneKey(uid(), phoneKey, excludeId)?.toDomain()
    override suspend fun findByName(name: String) = dao.findByName(uid(), name)?.toDomain()
    override suspend fun upsert(contact: Contact) = dao.upsert(contact.toEntity(uid()))
    override suspend fun delete(id: String) { dao.delete(uid(), id) }
    override suspend fun deviceLinked() = dao.deviceLinked(uid()).map { it.toDomain() }
    override suspend fun setDeviceMissing(id: String, missing: Boolean, now: Long) {
        dao.setDeviceMissing(uid(), id, missing, now)
    }
}

class RoomHabitRepository(private val db: AppDatabase, private val uid: () -> String) : HabitRepository {
    private val dao get() = db.habitDao()

    override fun observeHabits(): Flow<List<Habit>> = dao.observeHabits(uid()).map { l -> l.map { it.toDomain() } }

    override fun observeCompletions(): Flow<Map<String, Set<LocalDate>>> =
        dao.observeCompletions(uid()).map { rows ->
            rows.groupBy({ it.habitId }, { LocalDate.ofEpochDay(it.epochDay) }).mapValues { it.value.toSet() }
        }

    override suspend fun allHabits() = dao.getAll(uid()).map { it.toDomain() }
    override suspend fun getHabit(id: String) = dao.get(uid(), id)?.toDomain()
    override suspend fun completedDays(habitId: String): Set<LocalDate> =
        dao.completedDays(habitId).map { LocalDate.ofEpochDay(it) }.toSet()

    override suspend fun upsertHabit(habit: Habit) = dao.upsert(habit.toEntity(uid()))
    override suspend fun deleteHabit(id: String) { dao.delete(uid(), id) }

    override suspend fun setCompleted(habitId: String, date: LocalDate, completed: Boolean) {
        if (completed) dao.insertCompletion(HabitCompletionEntity(habitId, date.toEpochDay()))
        else dao.deleteCompletion(habitId, date.toEpochDay())
    }

    override suspend fun importIfAbsent(habits: List<Habit>, completions: Map<String, Set<LocalDate>>): Int =
        db.withTransaction {
            val owner = uid()
            val inserted = dao.insertHabitsIfAbsent(habits.map { it.toEntity(owner) })
            val validIds = habits.map { it.id }.toSet()
            dao.insertCompletionsIfAbsent(
                completions.filterKeys { it in validIds }
                    .flatMap { (id, days) -> days.map { HabitCompletionEntity(id, it.toEpochDay()) } }
            )
            inserted.count { it != -1L }
        }
}
