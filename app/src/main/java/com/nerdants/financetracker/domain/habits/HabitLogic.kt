// app/src/main/java/com/nerdants/financetracker/domain/habits/HabitLogic.kt   (NEW)
package com.nerdants.financetracker.domain.habits

import com.nerdants.financetracker.domain.model.FrequencyType
import com.nerdants.financetracker.domain.model.Habit
import com.nerdants.financetracker.domain.model.Schedule
import com.nerdants.financetracker.domain.model.Streaks
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** Weeks start on Monday (ISO), independent of the device locale, so results are reproducible. */
fun weekStart(d: LocalDate): LocalDate = d.minusDays((d.dayOfWeek.value - 1).toLong())

/** Is the habit expected on this weekday? WEEKLY habits have no fixed day, so they are never "due". */
fun Schedule.isDue(date: LocalDate): Boolean = when (type) {
    FrequencyType.DAILY -> true
    FrequencyType.CUSTOM_DAYS -> (daysMask shr (date.dayOfWeek.value - 1)) and 1 == 1
    FrequencyType.WEEKLY -> false
}

/**
 * Expected on [date]: scheduled that day, OR already completed that day (a bonus completion counts
 * as both done and expected, so it can never lower a percentage).
 */
fun isExpected(habit: Habit, date: LocalDate, done: Set<LocalDate>): Boolean =
    date in done || (!date.isBefore(habit.createdOn) && habit.schedule.isDue(date))

fun computeStreaks(schedule: Schedule, createdOn: LocalDate, done: Set<LocalDate>, today: LocalDate): Streaks {
    val start = listOfNotNull(createdOn, done.minOrNull()).min()
    return if (schedule.type == FrequencyType.WEEKLY) weekStreaks(schedule.timesPerWeek, start, done, today)
    else dayStreaks(schedule, start, done, today)
}

private fun dayStreaks(schedule: Schedule, start: LocalDate, done: Set<LocalDate>, today: LocalDate): Streaks {
    val days = generateSequence(start) { it.plusDays(1) }
        .takeWhile { !it.isAfter(today) }
        .filter { schedule.isDue(it) }
        .toList()

    var longest = 0
    var run = 0
    for (d in days) {
        if (d in done) { run++; longest = maxOf(longest, run) } else run = 0
    }

    var i = days.lastIndex
    if (i >= 0 && days[i] == today && today !in done) i--      // today is still open: it does not break the streak
    var current = 0
    while (i >= 0 && days[i] in done) { current++; i-- }
    return Streaks(current, longest)
}

/** Weekly streak = consecutive weeks in which the goal was met. */
private fun weekStreaks(timesPerWeek: Int, start: LocalDate, done: Set<LocalDate>, today: LocalDate): Streaks {
    val firstWeek = weekStart(start)
    val thisWeek = weekStart(today)
    val counts = done.groupingBy { weekStart(it) }.eachCount()

    // In the week the habit was created, only the remaining days can be required.
    fun required(week: LocalDate): Int =
        if (week == firstWeek) minOf(timesPerWeek, (ChronoUnit.DAYS.between(start, week.plusDays(6)) + 1).toInt())
        else timesPerWeek

    fun met(week: LocalDate) = (counts[week] ?: 0) >= required(week)

    var longest = 0
    var run = 0
    var w = firstWeek
    while (!w.isAfter(thisWeek)) {
        if (met(w)) { run++; longest = maxOf(longest, run) } else if (w != thisWeek) run = 0
        w = w.plusWeeks(1)
    }

    var current = 0
    var cw = if (met(thisWeek)) thisWeek else thisWeek.minusWeeks(1)     // an unfinished week does not break it
    while (!cw.isBefore(firstWeek) && met(cw)) { current++; cw = cw.minusWeeks(1) }
    return Streaks(current, longest)
}

fun weekCount(done: Set<LocalDate>, today: LocalDate): Int = done.count { weekStart(it) == weekStart(today) }

// ---------------------------------------------------------------- reminders

fun Schedule.remindsOn(date: LocalDate): Boolean = when (type) {
    FrequencyType.CUSTOM_DAYS -> isDue(date)
    else -> true                       // daily; weekly goals can be done any day
}

/** Next reminder strictly after [from], or null when the habit has no reminder. */
fun nextReminder(habit: Habit, from: LocalDateTime): LocalDateTime? {
    val minute = habit.reminderMinuteOfDay ?: return null
    val time = LocalTime.of(minute / 60, minute % 60)
    for (offset in 0..7) {
        val candidate = LocalDateTime.of(from.toLocalDate().plusDays(offset.toLong()), time)
        if (candidate.isAfter(from) && habit.schedule.remindsOn(candidate.toLocalDate())) return candidate
    }
    return null
}

/** Skip the notification when the habit is already done, not due today, or its weekly goal is met. */
fun shouldRemind(habit: Habit, done: Set<LocalDate>, today: LocalDate): Boolean = when {
    today in done -> false
    habit.schedule.type == FrequencyType.WEEKLY -> weekCount(done, today) < habit.schedule.timesPerWeek
    else -> habit.schedule.isDue(today)
}

fun weekdayLetter(d: DayOfWeek): String = d.name.first().toString()
