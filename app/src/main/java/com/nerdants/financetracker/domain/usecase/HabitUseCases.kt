// app/src/main/java/com/nerdants/financetracker/domain/usecase/HabitUseCases.kt   (NEW)
package com.nerdants.financetracker.domain.usecase

import com.nerdants.financetracker.domain.habits.DashboardData
import com.nerdants.financetracker.domain.habits.buildDashboard
import com.nerdants.financetracker.domain.model.Habit
import com.nerdants.financetracker.domain.model.Schedule
import com.nerdants.financetracker.domain.repository.HabitRepository
import com.nerdants.financetracker.domain.repository.LegacyHabitSource
import com.nerdants.financetracker.domain.repository.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.util.UUID

class ObserveDashboardUseCase(private val habits: HabitRepository) {
    operator fun invoke(today: Flow<LocalDate>, monthAnchor: Flow<LocalDate>, focusDate: Flow<LocalDate>): Flow<DashboardData> =
        combine(habits.observeHabits(), habits.observeCompletions(), today, monthAnchor, focusDate) { h, c, t, m, f ->
            buildDashboard(h, c, t, m, f)
        }
}

data class HabitDraft(
    val id: String?,
    val name: String,
    val iconKey: String,
    val colorArgb: Int,
    val schedule: Schedule,
    val reminderMinuteOfDay: Int?
)

class SaveHabitUseCase(
    private val habits: HabitRepository,
    private val scheduler: ReminderScheduler,
    private val today: () -> LocalDate = { LocalDate.now() },
    private val newId: () -> String = { UUID.randomUUID().toString() }
) {
    sealed interface Result {
        data class Saved(val habit: Habit) : Result
        data class Invalid(val nameError: String? = null, val scheduleError: String? = null) : Result
    }

    suspend operator fun invoke(draft: HabitDraft): Result {
        val name = draft.name.trim()
        val nameError = when {
            name.isEmpty() -> "Enter a name"
            name.length > 40 -> "Use 40 characters or fewer"
            else -> null
        }
        val scheduleError = when {
            !draft.schedule.isValid -> "Pick at least one day"
            draft.reminderMinuteOfDay != null && draft.reminderMinuteOfDay !in 0..1439 -> "Invalid reminder time"
            else -> null
        }
        if (nameError != null || scheduleError != null) return Result.Invalid(nameError, scheduleError)

        val old = draft.id?.let { habits.getHabit(it) }
        val habit = Habit(
            id = old?.id ?: draft.id ?: newId(),
            name = name,
            iconKey = draft.iconKey,
            colorArgb = draft.colorArgb,
            schedule = draft.schedule,
            reminderMinuteOfDay = draft.reminderMinuteOfDay,
            createdOn = old?.createdOn ?: today(),
            sortOrder = old?.sortOrder ?: 0
        )
        habits.upsertHabit(habit)
        if (habit.reminderMinuteOfDay != null) scheduler.schedule(habit) else scheduler.cancel(habit.id)
        return Result.Saved(habit)
    }
}

class DeleteHabitUseCase(private val habits: HabitRepository, private val scheduler: ReminderScheduler) {
    suspend operator fun invoke(id: String) {
        scheduler.cancel(id)
        habits.deleteHabit(id)           // completions are removed by the foreign key (ON DELETE CASCADE)
    }
}

class ToggleCompletionUseCase(
    private val habits: HabitRepository,
    private val today: () -> LocalDate = { LocalDate.now() }
) {
    /** Returns false (and does nothing) for a future date. */
    suspend operator fun invoke(habitId: String, date: LocalDate, completed: Boolean): Boolean {
        if (date.isAfter(today())) return false
        habits.setCompleted(habitId, date, completed)
        return true
    }
}

/** Copies habits and ticks from the previous Firestore-based version into Room. Nothing is deleted. */
class ImportLegacyHabitsUseCase(
    private val source: LegacyHabitSource,
    private val habits: HabitRepository,
    private val scheduler: ReminderScheduler
) {
    /** found = habits in the old store; added = habits that were not already in Room. */
    data class Result(val found: Int, val added: Int)

    suspend operator fun invoke(): Result {
        val legacy = source.load()
        if (legacy.habits.isEmpty()) return Result(0, 0)
        val added = habits.importIfAbsent(legacy.habits, legacy.completions)
        scheduler.rescheduleAll(habits.allHabits())
        return Result(legacy.habits.size, added)
    }
}
