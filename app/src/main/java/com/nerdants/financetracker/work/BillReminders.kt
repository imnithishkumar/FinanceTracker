// app/src/main/java/com/nerdants/financetracker/work/BillReminders.kt   (NEW)
package com.nerdants.financetracker.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import com.nerdants.financetracker.data.model.toCalendarDate
import com.nerdants.financetracker.data.model.Debt
import com.nerdants.financetracker.data.model.DebtPayment
import com.nerdants.financetracker.data.model.DebtType
import com.nerdants.financetracker.data.model.RecurringRule
import com.nerdants.financetracker.data.model.debtType
import com.nerdants.financetracker.data.repository.FinanceRepository
import com.nerdants.financetracker.domain.finance.BillLite
import com.nerdants.financetracker.domain.finance.DebtLite
import com.nerdants.financetracker.domain.finance.Frequency
import com.nerdants.financetracker.domain.finance.Recurrence
import com.nerdants.financetracker.domain.finance.RecurringSpec
import com.nerdants.financetracker.domain.finance.Reminders
import com.nerdants.financetracker.util.Money
import com.nerdants.financetracker.util.NotificationHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/** User settings for reminders (plain SharedPreferences: nothing secret). */
class ReminderPrefs(ctx: Context) {
    private val p = ctx.applicationContext.getSharedPreferences("reminder_settings", Context.MODE_PRIVATE)
    var enabled: Boolean
        get() = p.getBoolean("enabled", true)
        set(v) { p.edit().putBoolean("enabled", v).apply() }
    var leadDays: Int
        get() = p.getInt("lead_days", 1)
        set(v) { p.edit().putInt("lead_days", v).apply() }
}

// ---------------------------------------------------------------------------- mapping Firestore models to the pure logic
fun RecurringRule.toSpec(): RecurringSpec? {
    val start = runCatching { LocalDate.parse(startDate) }.getOrNull() ?: return null
    return RecurringSpec(
        start = start, frequency = Frequency.parse(frequency),
        end = endDate.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
        lastGenerated = lastGenerated.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
        daysMask = daysMask, marketDays = marketDays
    )
}

fun RecurringRule.toBill(): BillLite? = toSpec()?.let {
    BillLite(id, title, amount, it, active, remind, isExpense = type == "EXPENSE")
}

fun debtLites(debts: List<Debt>, payments: List<DebtPayment>): List<DebtLite> {
    val paid = payments.groupBy { it.debtId }.mapValues { (_, v) -> v.sumOf { it.amount } }
    return debts.map { d ->
        DebtLite(
            id = d.id, counterparty = d.counterparty, owe = d.debtType == DebtType.BORROWED,
            remaining = (d.amount - (paid[d.id] ?: 0.0)).coerceAtLeast(0.0),
            due = d.dueDate.toCalendarDate()
        )
    }
}

/** The single place that turns "what is coming up" into notifications. Used by the app and by the daily worker. */
object ReminderRunner {
    fun run(ctx: Context, rules: List<RecurringRule>, debts: List<DebtLite>, today: LocalDate = LocalDate.now()) {
        val prefs = ReminderPrefs(ctx)
        if (!prefs.enabled) return
        val owe = debts.associate { it.id to it.owe }
        val items = Reminders.compute(rules.mapNotNull { it.toBill() }, debts, today, prefs.leadDays)
        for (item in items) {
            val isOwe = item.key.removePrefix("debt:").substringBefore(':').let { owe[it] } ?: false
            val (title, text) = Reminders.describe(item, isOwe) { Money.format(it) }
            NotificationHelper.notifyOnce(ctx, item.key, title, text)
        }
    }
}

// ---------------------------------------------------------------------------- daily worker
/**
 * Runs about once a day (around 09:00): adds recurring entries that came due, then sends reminders.
 * It works from the Firestore cache when offline. Approximate timing: Android may delay it (Doze, battery saver).
 */
class BillReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()
        val repo = FinanceRepository()
        return try {
            val today = LocalDate.now()
            val rules = repo.recurringRulesOnce(uid)
            for (rule in rules.filter { it.active }) {
                val spec = rule.toSpec() ?: continue
                val due = Recurrence.due(spec, today)
                // Offline the commit waits for the network; the write is already queued locally, so do not block on it.
                withTimeoutOrNull(10_000) { repo.generateRecurring(uid, rule, due) {}?.await() }
            }
            val debts = repo.debtsOnce(uid)
            val payments = repo.debtPaymentsOnce(uid)
            ReminderRunner.run(applicationContext, rules, debtLites(debts, payments), today)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.success()
        }
    }
}

object BillReminderScheduler {
    private const val NAME = "bill_reminders_daily"

    /** Queued once; KEEP means opening the app does not reset the schedule. Re-queued automatically after a reboot. */
    fun schedule(ctx: Context) {
        val now = LocalDateTime.now()
        var first = now.with(LocalTime.of(9, 0))
        if (!first.isAfter(now)) first = first.plusDays(1)
        val delay = Duration.between(now, first).toMinutes().coerceAtLeast(1)
        val req = PeriodicWorkRequestBuilder<BillReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delay, TimeUnit.MINUTES).build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, req)
    }
}
