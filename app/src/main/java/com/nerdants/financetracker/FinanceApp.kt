// app/src/main/java/com/nerdants/financetracker/FinanceApp.kt   (REPLACE)
// Adds the daily bill-reminder worker.
package com.nerdants.financetracker

import android.app.Application
import com.google.firebase.auth.FirebaseAuth
import com.nerdants.financetracker.data.repository.appFirestore
import com.nerdants.financetracker.data.repository.onChangeQueued
import com.nerdants.financetracker.data.sync.NetworkStatus
import com.nerdants.financetracker.data.sync.PendingChanges
import com.nerdants.financetracker.data.sync.PrefsChangeCountStore
import com.nerdants.financetracker.data.sync.UploadWorker
import com.nerdants.financetracker.util.NotificationHelper
import com.nerdants.financetracker.work.BillReminderScheduler
import com.nerdants.financetracker.work.HabitNotifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class FinanceApp : Application() {

    lateinit var container: AppContainer
        private set

    val network by lazy { NetworkStatus(this) }
    val pendingChanges by lazy {
        PendingChanges(
            PrefsChangeCountStore(getSharedPreferences("pending_changes", MODE_PRIVATE)), appScope,
            uid = { FirebaseAuth.getInstance().currentUser?.uid }, awaitServer = { appFirestore.waitForPendingWrites().await() }
        )
    }

    /** Lets Android finish the upload if something is still waiting. Called when it may be the last chance to ask. */
    fun uploadLater() { if (pendingChanges.waiting.value > 0) UploadWorker.schedule(this) }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannel(this)
        HabitNotifications.createChannel(this)

        container = AppContainer(this)

        onChangeQueued = { pendingChanges.changed(); if (!network.isOnline()) uploadLater() }

        // Everything slow runs beside the first screen, not before it.
        appScope.launch { runCatching { appFirestore; pendingChanges.resume() } }
        // Daily check (about 09:00) for recurring entries that came due and bills / debts that are coming up.
        appScope.launch { BillReminderScheduler.schedule(this@FinanceApp) }

        // Re-queue habit reminders (survives reboot already; this also fixes clock / time-zone changes).
        appScope.launch {
            runCatching { container.reminderScheduler.rescheduleAll(container.habitRepository.allHabits()) }
        }
    }
}
