// app/src/test/java/com/nerdants/financetracker/domain/HabitLogicTest.kt   (NEW)
package com.nerdants.financetracker.domain

import com.nerdants.financetracker.domain.habits.buildDashboard
import com.nerdants.financetracker.domain.habits.computeStreaks
import com.nerdants.financetracker.domain.habits.dayCells
import com.nerdants.financetracker.domain.habits.nextReminder
import com.nerdants.financetracker.domain.habits.shouldRemind
import com.nerdants.financetracker.domain.habits.weekCount
import com.nerdants.financetracker.domain.model.Schedule
import com.nerdants.financetracker.domain.model.Streaks
import com.nerdants.financetracker.testutil.TODAY
import com.nerdants.financetracker.testutil.testHabit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class HabitLogicTest {
    private fun d(offset: Int): LocalDate = TODAY.plusDays(offset.toLong())
    private val monWed = Schedule.customDays(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY))

    // ---- schedule
    @Test fun customDaysMaskAndDueDays() {
        assertEquals(0b0000101, monWed.daysMask)
        assertTrue(monWed.isValid)
        assertFalse(Schedule.customDays(emptySet()).isValid)
        assertFalse(Schedule.weekly(8).isValid)
    }

    // ---- daily streaks
    @Test fun noCompletionsMeansZero() = assertEquals(Streaks(0, 0), computeStreaks(Schedule.daily(), d(-10), emptySet(), TODAY))
    @Test fun threeDaysEndingToday() = assertEquals(Streaks(3, 3), computeStreaks(Schedule.daily(), d(-10), setOf(d(0), d(-1), d(-2)), TODAY))
    @Test fun todayStillOpenDoesNotBreakTheStreak() = assertEquals(Streaks(2, 2), computeStreaks(Schedule.daily(), d(-10), setOf(d(-1), d(-2)), TODAY))
    @Test fun gapBreaksCurrentButLongestIsKept() =
        assertEquals(Streaks(2, 4), computeStreaks(Schedule.daily(), d(-10), setOf(d(0), d(-1), d(-4), d(-5), d(-6), d(-7)), TODAY))
    @Test fun missedYesterdayAndTodayOpenIsZero() = assertEquals(Streaks(0, 2), computeStreaks(Schedule.daily(), d(-10), setOf(d(-2), d(-3)), TODAY))

    // ---- custom days (Mon and Wed; TODAY is a Monday)
    @Test fun customStreakSkipsRestDays() = assertEquals(Streaks(4, 4), computeStreaks(monWed, d(-30), setOf(d(0), d(-5), d(-7), d(-12)), TODAY))
    @Test fun customMissedScheduledDayBreaks() = assertEquals(Streaks(1, 1), computeStreaks(monWed, d(-30), setOf(d(0), d(-7)), TODAY))
    @Test fun restDayTodayKeepsTheStreak() = assertEquals(Streaks(3, 3), computeStreaks(monWed, d(-30), setOf(d(0), d(-5), d(-7)), d(1)))
    @Test fun missingTheLastScheduledDayBreaksIt() = assertEquals(Streaks(0, 2), computeStreaks(monWed, d(-30), setOf(d(-5), d(-7)), d(1)))

    // ---- weekly goals (3 per week, weeks start Monday)
    private val w3 = Schedule.weekly(3)
    private val lastWeek = setOf(d(-7), d(-5), d(-3))
    private val twoWeeksAgo = setOf(d(-14), d(-12), d(-10))
    @Test fun weeklyLastWeekMet() = assertEquals(Streaks(1, 1), computeStreaks(w3, d(-60), lastWeek, TODAY))
    @Test fun weeklyTwoWeeksInARow() = assertEquals(Streaks(2, 2), computeStreaks(w3, d(-60), lastWeek + twoWeeksAgo, TODAY))
    @Test fun weeklyThisWeekMetExtendsIt() =
        assertEquals(Streaks(2, 2), computeStreaks(w3, d(-60), lastWeek + setOf(d(0), d(1), d(2)), d(2)))
    @Test fun weeklyMissedWeekResetsCurrentKeepsLongest() =
        assertEquals(Streaks(0, 1), computeStreaks(w3, d(-60), twoWeeksAgo + lastWeek.take(1), TODAY))
    @Test fun weeklyCreationWeekOnlyNeedsRemainingDays() =
        assertEquals(Streaks(1, 1), computeStreaks(w3, d(5), setOf(d(5), d(6)), d(6)))
    @Test fun weekCountCountsOnlyTheSameWeek() = assertEquals(2, weekCount(setOf(d(0), d(2), d(-1)), d(3)))

    // ---- reminders
    private val h = testHabit(reminder = 8 * 60 + 30)
    @Test fun reminderLaterToday() = assertEquals(LocalDateTime.of(TODAY, LocalTime.of(8, 30)), nextReminder(h, LocalDateTime.of(TODAY, LocalTime.of(7, 0))))
    @Test fun reminderAlreadyPassedMovesToTomorrow() = assertEquals(LocalDateTime.of(d(1), LocalTime.of(8, 30)), nextReminder(h, LocalDateTime.of(TODAY, LocalTime.of(9, 0))))
    @Test fun reminderExactlyNowMovesToTomorrow() = assertEquals(LocalDateTime.of(d(1), LocalTime.of(8, 30)), nextReminder(h, LocalDateTime.of(TODAY, LocalTime.of(8, 30))))
    @Test fun noReminderMeansNull() = assertNull(nextReminder(testHabit(), LocalDateTime.of(TODAY, LocalTime.of(7, 0))))
    @Test fun customReminderSkipsRestDays() =
        assertEquals(LocalDateTime.of(d(2), LocalTime.of(10, 0)), nextReminder(testHabit(schedule = monWed, reminder = 600), LocalDateTime.of(TODAY, LocalTime.of(11, 0))))
    @Test fun shouldRemindRules() {
        assertTrue(shouldRemind(testHabit(), emptySet(), TODAY))
        assertFalse(shouldRemind(testHabit(), setOf(TODAY), TODAY))                                   // already done
        assertFalse(shouldRemind(testHabit(schedule = monWed), emptySet(), d(1)))                     // rest day
        assertTrue(shouldRemind(testHabit(schedule = Schedule.weekly(2)), setOf(d(-1)), TODAY))       // goal still open
        assertFalse(shouldRemind(testHabit(schedule = Schedule.weekly(2)), setOf(TODAY, d(1)), d(2))) // goal met this week
    }

    // ---- dashboard
    @Test fun dashboardTotalsAndEmptyState() {
        val a = testHabit("a"); val b = testHabit("b", monWed); val c = testHabit("c", Schedule.weekly(2))
        val comp = mapOf("a" to setOf(d(0), d(-1)), "b" to setOf(d(0)), "c" to setOf(d(0)))
        val dash = buildDashboard(listOf(a, b, c), comp, TODAY)
        assertEquals(3, dash.doneOnDay); assertEquals(3, dash.dueOnDay); assertEquals(1f, dash.progress, 0f)
        assertEquals(7, dash.week.size); assertEquals(31, dash.month.size)
        assertTrue(dash.month.last().isFuture)
        assertEquals(2, dash.bestCurrentStreak); assertEquals(4, dash.totalCompletions)

        val empty = buildDashboard(emptyList(), emptyMap(), TODAY)
        assertEquals(0f, empty.progress, 0f); assertEquals(0, empty.bestCurrentStreak)
    }

    @Test fun focusingAnEarlierDayShowsThatDay() {
        val a = testHabit("a")
        val view = buildDashboard(listOf(a), mapOf("a" to setOf(d(-1))), TODAY, focusDate = d(-1))
        assertTrue(view.items.single().completed)
        assertFalse(buildDashboard(listOf(a), mapOf("a" to setOf(d(-1))), TODAY).items.single().completed)
    }

    @Test fun bonusCompletionNeverLowersTheRatio() {
        val cell = dayCells(listOf(testHabit("a"), testHabit("c", Schedule.weekly(2))), mapOf("c" to setOf(d(-1))), d(-1), d(-1), TODAY).single()
        assertEquals(1 to 2, cell.done to cell.due)
    }
}
