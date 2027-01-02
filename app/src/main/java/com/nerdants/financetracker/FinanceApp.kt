// app/src/main/java/com/nerdants/financetracker/FinanceApp.kt   (REPLACE)
// Adds the daily bill-reminder worker.
package com.nerdants.financetracker

import android.app.Application
import com.nerdants.financetracker.data.repository.appFirestore
import com.nerdants.financetracker.util.NotificationHelper
import com.nerdants.financetracker.work.BillReminderScheduler
import com.nerdants.financetracker.work.HabitNotifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FinanceApp : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannel(this)
        HabitNotifications.createChannel(this)

        container = AppContainer(this)

        // Everything slow runs beside the first screen, not before it.
        appScope.launch { runCatching { appFirestore } }
        // Daily check (about 09:00) for recurring entries that came due and bills / debts that are coming up.
        appScope.launch { BillReminderScheduler.schedule(this@FinanceApp) }

        // Re-queue habit reminders (survives reboot already; this also fixes clock / time-zone changes).
        appScope.launch {
            runCatching { container.reminderScheduler.rescheduleAll(container.habitRepository.allHabits()) }
        }
    }
}
