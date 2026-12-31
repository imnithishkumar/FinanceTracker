// app/src/main/java/com/nerdants/financetracker/domain/habits/Dashboard.kt   (NEW)
package com.nerdants.financetracker.domain.habits

import com.nerdants.financetracker.domain.model.FrequencyType
import com.nerdants.financetracker.domain.model.Habit
import com.nerdants.financetracker.domain.model.Streaks
import java.time.LocalDate
import java.time.YearMonth

data class HabitDayStatus(
    val habit: Habit,
    val completed: Boolean,             // completed on the focus day
    val due: Boolean,                   // expected on the focus day (or completed that day)
    val streaks: Streaks,               // as of today
    val weekCount: Int,                 // completions in the focus day's week (WEEKLY habits)
    val weekTarget: Int?                // null unless WEEKLY
)

/** One calendar day: how many habits were done out of how many were expected. */
data class DayCell(val date: LocalDate, val done: Int, val due: Int, val isFuture: Boolean = false) {
    val ratio: Float get() = if (due == 0) 0f else done.toFloat() / due
}

data class DashboardData(
    val today: LocalDate,
    val focusDate: LocalDate,           // the day being ticked (today by default, or an earlier day)
    val items: List<HabitDayStatus>,
    val doneOnDay: Int,
    val dueOnDay: Int,
    val week: List<DayCell>,            // last 7 days, oldest first
    val monthStart: LocalDate,
    val month: List<DayCell>,           // every day of the displayed month
    val bestCurrentStreak: Int,
    val longestEver: Int,
    val rate30: Float,                  // completion rate of the last 30 days
    val totalCompletions: Int
) {
    val progress: Float get() = if (dueOnDay == 0) 0f else doneOnDay.toFloat() / dueOnDay
}

fun dayCells(
    habits: List<Habit>, completions: Map<String, Set<LocalDate>>,
    from: LocalDate, to: LocalDate, today: LocalDate
): List<DayCell> = generateSequence(from) { it.plusDays(1) }
    .takeWhile { !it.isAfter(to) }
    .map { day ->
        if (day.isAfter(today)) DayCell(day, 0, 0, isFuture = true)
        else {
            var done = 0
            var due = 0
            for (h in habits) {
                val d = completions[h.id].orEmpty()
                if (isExpected(h, day, d)) { due++; if (day in d) done++ }
            }
            DayCell(day, done, due)
        }
    }.toList()

fun buildDashboard(
    habits: List<Habit>,
    completions: Map<String, Set<LocalDate>>,
    today: LocalDate,
    monthAnchor: LocalDate = today,
    focusDate: LocalDate = today
): DashboardData {
    val items = habits.map { h ->
        val done = completions[h.id].orEmpty()
        val weekly = h.schedule.type == FrequencyType.WEEKLY
        HabitDayStatus(
            habit = h,
            completed = focusDate in done,
            due = isExpected(h, focusDate, done),
            streaks = computeStreaks(h.schedule, h.createdOn, done, today),
            weekCount = if (weekly) weekCount(done, focusDate) else 0,
            weekTarget = if (weekly) h.schedule.timesPerWeek else null
        )
    }
    val month = YearMonth.from(monthAnchor)
    val last30 = dayCells(habits, completions, today.minusDays(29), today, today)
    val dueSum = last30.sumOf { it.due }
    return DashboardData(
        today = today,
        focusDate = focusDate,
        items = items,
        doneOnDay = items.count { it.completed },
        dueOnDay = items.count { it.due },
        week = dayCells(habits, completions, today.minusDays(6), today, today),
        monthStart = month.atDay(1),
        month = dayCells(habits, completions, month.atDay(1), month.atEndOfMonth(), today),
        bestCurrentStreak = items.maxOfOrNull { it.streaks.current } ?: 0,
        longestEver = items.maxOfOrNull { it.streaks.longest } ?: 0,
        rate30 = if (dueSum == 0) 0f else last30.sumOf { it.done }.toFloat() / dueSum,
        totalCompletions = completions.values.sumOf { it.size }
    )
}
