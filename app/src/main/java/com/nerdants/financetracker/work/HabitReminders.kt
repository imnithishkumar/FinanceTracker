// app/src/main/java/com/nerdants/financetracker/work/HabitReminders.kt   (NEW)
package com.nerdants.financetracker.work

import com.nerdants.financetracker.R
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.nerdants.financetracker.FinanceApp
import com.nerdants.financetracker.MainActivity
import com.nerdants.financetracker.domain.habits.nextReminder
import com.nerdants.financetracker.domain.habits.shouldRemind
import com.nerdants.financetracker.domain.model.Habit
import com.nerdants.financetracker.domain.repository.ReminderScheduler
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * Reminders use WorkManager, not AlarmManager exact alarms:
 *  - no SCHEDULE_EXACT_ALARM / USE_EXACT_ALARM permission (Android 12 restricts it, Android 13 limits
 *    USE_EXACT_ALARM to alarm and calendar apps, and Android 14 denies SCHEDULE_EXACT_ALARM by default);
 *  - work survives reboot and app updates; Doze may delay it by a few minutes, which is fine for a habit nudge.
 * One unique one-time job per habit; each run schedules the next occurrence.
 */
class WorkManagerReminderScheduler(
    private val context: Context,
    private val now: () -> LocalDateTime = { LocalDateTime.now() }
) : ReminderScheduler {

    private val workManager get() = WorkManager.getInstance(context)

    override fun schedule(habit: Habit) {
        val start = now()
        val next = nextReminder(habit, start) ?: return cancel(habit.id)
        val delayMs = Duration.between(start, next).toMillis().coerceAtLeast(1_000L)
        val request = OneTimeWorkRequestBuilder<HabitReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(HabitReminderWorker.KEY_HABIT_ID to habit.id))
            .build()
        workManager.enqueueUniqueWork(workName(habit.id), ExistingWorkPolicy.REPLACE, request)
    }

    override fun cancel(habitId: String) {
        workManager.cancelUniqueWork(workName(habitId))
    }

    /** Called at app start and after sign-in: it also repairs reminders after a time-zone or clock change. */
    override fun rescheduleAll(habits: List<Habit>) {
        habits.forEach { if (it.reminderMinuteOfDay != null) schedule(it) else cancel(it.id) }
    }

    private fun workName(habitId: String) = "habit_reminder_$habitId"
}

class HabitReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val habitId = inputData.getString(KEY_HABIT_ID) ?: return Result.failure()
        val container = (applicationContext as FinanceApp).container
        val habit = container.habitRepository.getHabit(habitId)
            ?: return Result.success()                    // deleted, or another user is signed in: stop the chain
        val done = container.habitRepository.completedDays(habitId)
        if (shouldRemind(habit, done, LocalDate.now())) HabitNotifications.show(applicationContext, habit)
        container.reminderScheduler.schedule(habit)       // queue tomorrow's (or the next due day's) reminder
        return Result.success()
    }

    companion object { const val KEY_HABIT_ID = "habit_id" }
}

object HabitNotifications {
    const val CHANNEL_ID = "habit_reminders"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "Habit reminders", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "Daily nudges for your habits" }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    @SuppressLint("MissingPermission")      // guarded by areNotificationsEnabled()
    fun show(context: Context, habit: Habit) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        createChannel(context)
        val open = PendingIntent.getActivity(
            context, habit.id.hashCode(), Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF0678BF.toInt())
            .setContentTitle(habit.name)
            .setContentText("Time for your habit")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(habit.id.hashCode(), notification)
    }
}
