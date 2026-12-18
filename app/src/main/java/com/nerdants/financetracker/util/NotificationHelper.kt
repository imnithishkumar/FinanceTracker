// app/src/main/java/com/example/financetracker/util/NotificationHelper.kt
package com.nerdants.financetracker.util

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
import java.time.YearMonth

object NotificationHelper {
    private const val CHANNEL_ID = "budget_alerts"

    fun createChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CHANNEL_ID, "Budget alerts", NotificationManager.IMPORTANCE_HIGH)
            ch.description = "Alerts when spending exceeds a budget threshold"
            ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    /** Fires at most once per budget (per month, per limit value). */
    @SuppressLint("MissingPermission") // guarded by areNotificationsEnabled()
    fun notifyBudgetExceeded(ctx: Context, s: BudgetStatus) {
        val nm = NotificationManagerCompat.from(ctx)
        if (!nm.areNotificationsEnabled()) return

        val prefs = ctx.getSharedPreferences("budget_alerts", Context.MODE_PRIVATE)
        val key = "${YearMonth.now()}|${s.id}|${s.limit}"
        if (prefs.getBoolean(key, false)) return
        prefs.edit().putBoolean(key, true).apply()

        val pi = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Budget exceeded: ${s.label}")
            .setContentText("Spent ${Money.format(s.spent)} of ${Money.format(s.limit)} this month")
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        nm.notify(s.id.hashCode(), n)
    }
}
