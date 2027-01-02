// app/src/main/java/com/nerdants/financetracker/data/repository/SyncedHabitRepository.kt
package com.nerdants.financetracker.data.repository

import com.nerdants.financetracker.domain.model.Habit
import com.nerdants.financetracker.domain.repository.CloudHabitRepository
import com.nerdants.financetracker.domain.repository.HabitRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

/**
 * Habits used to live only on one phone. They are read and written [local]ly until [moveToCloud] has copied every
 * one of them and the server has confirmed it; from then on [cloud] is used. If the copy fails (offline, rules not
 * deployed yet) nothing changes and it is tried again at the next start. The local copy is never deleted.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SyncedHabitRepository(
    private val local: HabitRepository,
    private val cloud: CloudHabitRepository,
    private val isMoved: () -> Boolean,                 // per signed-in user
    private val markMoved: () -> Unit
) : HabitRepository {

    private val switched = MutableStateFlow(0)
    private val writes = Mutex()
    private fun current(): HabitRepository = if (isMoved()) cloud else local

    /** Returns whether the cloud already held habits (from another phone), or null if they were already moved. */
    suspend fun moveToCloud(): Boolean? {
        if (isMoved()) return null
        val hadHabits = !cloud.isEmptyOnServer()
        var uploaded = emptyList<String>()
        while (true) {
            val habits = local.allHabits()
            val days = local.observeCompletions().first()
            cloud.upload(habits, days)
            (uploaded - habits.map { it.id }.toSet()).forEach { cloud.deleteHabit(it) }
            uploaded = habits.map { it.id }
            val done = writes.withLock {                // a tick made during the upload means: once more
                val same = local.allHabits() == habits && local.observeCompletions().first() == days
                if (same) { markMoved(); switched.value++ }
                same
            }
            if (done) return hadHabits
        }
    }

    override fun observeHabits(): Flow<List<Habit>> = switched.flatMapLatest { current().observeHabits() }
    override fun observeCompletions(): Flow<Map<String, Set<LocalDate>>> = switched.flatMapLatest { current().observeCompletions() }
    override suspend fun allHabits() = current().allHabits()
    override suspend fun getHabit(id: String) = current().getHabit(id)
    override suspend fun completedDays(habitId: String) = current().completedDays(habitId)

    override suspend fun upsertHabit(habit: Habit) = writes.withLock { current().upsertHabit(habit) }
    override suspend fun deleteHabit(id: String) = writes.withLock { current().deleteHabit(id) }
    override suspend fun setCompleted(habitId: String, date: LocalDate, completed: Boolean) =
        writes.withLock { current().setCompleted(habitId, date, completed) }
    override suspend fun importIfAbsent(habits: List<Habit>, completions: Map<String, Set<LocalDate>>) =
        writes.withLock { current().importIfAbsent(habits, completions) }
}
