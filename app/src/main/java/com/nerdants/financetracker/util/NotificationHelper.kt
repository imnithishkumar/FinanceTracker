// app/src/main/java/com/nerdants/financetracker/util/NotificationHelper.kt   (REPLACE)
// Adds the "Bill and due-date reminders" channel and notifyOnce().
package com.nerdants.financetracker.util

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
import com.nerdants.financetracker.MainActivity
import com.nerdants.financetracker.data.model.BudgetStatus
import java.time.LocalDate
import java.time.YearMonth

object NotificationHelper {
    private const val BUDGET_CHANNEL = "budget_alerts"
    private const val DEBT_CHANNEL = "debt_reminders"
    private const val REMINDER_CHANNEL = "bill_reminders"

    fun createChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(BUDGET_CHANNEL, "Budget alerts", NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = "Alerts when spending exceeds a budget threshold" }
            )
            nm.createNotificationChannel(
                NotificationChannel(DEBT_CHANNEL, "Debt reminders", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Debts that are due soon or overdue" }
            )
            nm.createNotificationChannel(
                NotificationChannel(REMINDER_CHANNEL, "Bill and due-date reminders", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Upcoming recurring bills and debt due dates" }
            )
        }
    }

    private fun openApp(ctx: Context) = PendingIntent.getActivity(
        ctx, 0, Intent(ctx, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    /** Fires at most once per budget (per month, per limit value). */
    @SuppressLint("MissingPermission") // guarded by areNotificationsEnabled()
    fun notifyBudgetExceeded(ctx: Context, s: BudgetStatus) {
        val nm = NotificationManagerCompat.from(ctx)
        if (!nm.areNotificationsEnabled()) return
        val prefs = ctx.getSharedPreferences("budget_alerts", Context.MODE_PRIVATE)
        val key = "${YearMonth.now()}|${s.id}|${s.limit}"
        if (prefs.getBoolean(key, false)) return
        prefs.edit().putBoolean(key, true).apply()

        val n = NotificationCompat.Builder(ctx, BUDGET_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF0678BF.toInt())
            .setContentTitle("Budget exceeded: ${s.label}")
            .setContentText("Spent ${Money.format(s.spent)} of ${Money.format(s.limit)} this month")
            .setContentIntent(openApp(ctx))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        nm.notify(s.id.hashCode(), n)
    }

    /** At most one reminder per debt, per kind (overdue / due soon), per day. Sent when the app is opened. */
    @SuppressLint("MissingPermission") // guarded by areNotificationsEnabled()
    fun notifyDebt(ctx: Context, debtId: String, kind: String, title: String, text: String) {
        val nm = NotificationManagerCompat.from(ctx)
        if (!nm.areNotificationsEnabled()) return
        val prefs = ctx.getSharedPreferences("debt_reminders", Context.MODE_PRIVATE)
        val key = "${LocalDate.now()}|$debtId|$kind"
        if (prefs.getBoolean(key, false)) return
        prefs.edit().putBoolean(key, true).apply()

        val n = NotificationCompat.Builder(ctx, DEBT_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF0678BF.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openApp(ctx))
            .setAutoCancel(true)
            .build()
        nm.notify("$debtId|$kind".hashCode(), n)
    }

    /**
     * Shows a reminder at most once per [key] (keys contain the due date, so every occurrence is announced once).
     * Remembered keys older than 120 days are dropped so the preference file stays small.
     */
    @SuppressLint("MissingPermission") // guarded by areNotificationsEnabled()
    fun notifyOnce(ctx: Context, key: String, title: String, text: String) {
        val nm = NotificationManagerCompat.from(ctx)
        if (!nm.areNotificationsEnabled()) return
        val prefs = ctx.getSharedPreferences("reminder_keys", Context.MODE_PRIVATE)
        if (prefs.contains(key)) return
        val today = LocalDate.now().toEpochDay()
        val edit = prefs.edit()
        prefs.all.forEach { (k, v) -> if (v is Long && today - v > 120) edit.remove(k) }
        edit.putLong(key, today).apply()

        val n = NotificationCompat.Builder(ctx, REMINDER_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF0678BF.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openApp(ctx))
            .setAutoCancel(true)
            .build()
        nm.notify(key.hashCode(), n)
    }
}
