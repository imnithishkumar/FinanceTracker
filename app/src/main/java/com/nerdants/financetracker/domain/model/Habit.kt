// app/src/main/java/com/nerdants/financetracker/domain/model/Habit.kt   (NEW)
package com.nerdants.financetracker.domain.model

import java.time.DayOfWeek
import java.time.LocalDate

enum class FrequencyType { DAILY, WEEKLY, CUSTOM_DAYS }

/**
 * DAILY        every day.
 * CUSTOM_DAYS  only on the chosen weekdays ([daysMask]: bit 0 = Monday ... bit 6 = Sunday).
 * WEEKLY       "[timesPerWeek] times per week", on any days. The goal is per week, so it has no fixed day.
 */
data class Schedule(val type: FrequencyType, val daysMask: Int = 0, val timesPerWeek: Int = 1) {

    val days: Set<DayOfWeek>
        get() = DayOfWeek.values().filter { (daysMask shr (it.value - 1)) and 1 == 1 }.toSet()

    val isValid: Boolean
        get() = when (type) {
            FrequencyType.DAILY -> true
            FrequencyType.WEEKLY -> timesPerWeek in 1..7
            FrequencyType.CUSTOM_DAYS -> (daysMask and 0x7F) != 0
        }

    companion object {
        fun daily() = Schedule(FrequencyType.DAILY)
        fun weekly(timesPerWeek: Int) = Schedule(FrequencyType.WEEKLY, timesPerWeek = timesPerWeek)
        fun customDays(days: Set<DayOfWeek>) = Schedule(FrequencyType.CUSTOM_DAYS, daysMask = maskOf(days))
        fun maskOf(days: Set<DayOfWeek>): Int = days.fold(0) { m, d -> m or (1 shl (d.value - 1)) }
    }
}

data class Habit(
    val id: String,
    val name: String,
    val iconKey: String,
    val colorArgb: Int,
    val schedule: Schedule,
    val reminderMinuteOfDay: Int?,      // 0..1439, null = no reminder
    val createdOn: LocalDate,
    val sortOrder: Int = 0
)

data class Streaks(val current: Int, val longest: Int)
