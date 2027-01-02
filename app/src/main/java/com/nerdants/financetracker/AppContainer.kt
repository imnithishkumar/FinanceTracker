// app/src/main/java/com/nerdants/financetracker/AppContainer.kt   (NEW)
package com.nerdants.financetracker

import android.app.Application
import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.nerdants.financetracker.data.device.AndroidDeviceContactsSource
import com.nerdants.financetracker.data.local.AppDatabase
import com.nerdants.financetracker.data.repository.FinanceRepository
import com.nerdants.financetracker.data.repository.FirestoreContactRepository
import com.nerdants.financetracker.data.repository.FirestoreDebtLinkRepository
import com.nerdants.financetracker.data.repository.FirestoreLegacyHabitSource
import com.nerdants.financetracker.data.repository.FirestoreHabitRepository
import com.nerdants.financetracker.data.repository.RoomContactRepository
import com.nerdants.financetracker.data.repository.RoomHabitRepository
import com.nerdants.financetracker.data.repository.SyncedContactRepository
import com.nerdants.financetracker.data.repository.SyncedHabitRepository
import com.nerdants.financetracker.domain.repository.ContactRepository
import com.nerdants.financetracker.domain.repository.DebtLinkRepository
import com.nerdants.financetracker.domain.repository.DeviceContactsSource
import com.nerdants.financetracker.domain.repository.HabitRepository
import com.nerdants.financetracker.domain.repository.LegacyHabitSource
import com.nerdants.financetracker.domain.repository.ReminderScheduler
import com.nerdants.financetracker.domain.usecase.DeleteContactUseCase
import com.nerdants.financetracker.domain.usecase.DeleteHabitUseCase
import com.nerdants.financetracker.domain.usecase.DetachFromDeviceUseCase
import com.nerdants.financetracker.domain.usecase.ImportLegacyHabitsUseCase
import com.nerdants.financetracker.domain.usecase.LinkLegacyDebtsUseCase
import com.nerdants.financetracker.domain.usecase.ObserveContactSummariesUseCase
import com.nerdants.financetracker.domain.usecase.ObserveDashboardUseCase
import com.nerdants.financetracker.domain.usecase.SaveContactUseCase
import com.nerdants.financetracker.domain.usecase.SaveHabitUseCase
import com.nerdants.financetracker.domain.usecase.SyncDeviceContactsUseCase
import com.nerdants.financetracker.domain.usecase.ToggleCompletionUseCase
import com.nerdants.financetracker.work.WorkManagerReminderScheduler

/**
 * Hand-written dependency container. The project has no DI framework and its ViewModels are
 * created with plain factories, so this follows that style instead of adding Hilt and refactoring
 * every ViewModel. It is the only place that knows the concrete classes.
 */
class AppContainer(private val app: Application) {

    private val currentUid: () -> String? = { FirebaseAuth.getInstance().currentUser?.uid }
    private val uidOrEmpty: () -> String = { currentUid().orEmpty() }

    val database: AppDatabase by lazy { AppDatabase.build(app) }
    private val financeRepository: FinanceRepository by lazy { FinanceRepository() }

    private val syncedHabits by lazy {
        SyncedHabitRepository(
            local = RoomHabitRepository(database, uidOrEmpty), cloud = FirestoreHabitRepository(uidOrEmpty),
            isMoved = { prefs().getBoolean(cloudKey(), false) }, markMoved = { prefs().edit().putBoolean(cloudKey(), true).apply() }
        )
    }
    val habitRepository: HabitRepository get() = syncedHabits
    private val syncedContacts by lazy {
        SyncedContactRepository(
            local = RoomContactRepository(database, uidOrEmpty), cloud = FirestoreContactRepository(uidOrEmpty),
            isMoved = { prefs().getBoolean(peopleKey(), false) }, markMoved = { prefs().edit().putBoolean(peopleKey(), true).apply() }
        )
    }
    val contactRepository: ContactRepository get() = syncedContacts

    /** Copies people from this phone to the user's account once. Safe to call whenever there is a connection. */
    suspend fun movePeopleToCloud() { if (currentUid() != null) syncedContacts.moveToCloud() }
    private fun peopleKey() = "people_in_cloud_${uidOrEmpty()}"
    val deviceContacts: DeviceContactsSource by lazy { AndroidDeviceContactsSource(app) }
    val debtLinks: DebtLinkRepository by lazy { FirestoreDebtLinkRepository(financeRepository, currentUid) }
    val legacyHabits: LegacyHabitSource by lazy { FirestoreLegacyHabitSource(financeRepository, currentUid) }
    val reminderScheduler: ReminderScheduler by lazy { WorkManagerReminderScheduler(app) }

    // contacts
    val saveContact by lazy { SaveContactUseCase(contactRepository) }
    val deleteContact by lazy { DeleteContactUseCase(contactRepository, debtLinks) }
    val observeContactSummaries by lazy { ObserveContactSummariesUseCase(contactRepository) }
    val syncDeviceContacts by lazy { SyncDeviceContactsUseCase(contactRepository, deviceContacts) }
    val detachFromDevice by lazy { DetachFromDeviceUseCase(contactRepository) }
    val linkLegacyDebts by lazy { LinkLegacyDebtsUseCase(contactRepository, debtLinks) }

    // habits
    val observeDashboard by lazy { ObserveDashboardUseCase(habitRepository) }
    val saveHabit by lazy { SaveHabitUseCase(habitRepository, reminderScheduler) }
    val deleteHabit by lazy { DeleteHabitUseCase(habitRepository, reminderScheduler) }
    val toggleCompletion by lazy { ToggleCompletionUseCase(habitRepository) }
    val importLegacyHabits by lazy { ImportLegacyHabitsUseCase(legacyHabits, habitRepository, reminderScheduler) }

    /**
     * Copies habits from this phone to the user's account once. Safe to call at every start; fails quietly when offline.
     * Habits already in the account came from another phone, where the import of old habits has been done.
     */
    suspend fun moveHabitsToCloud() {
        val hadHabits = syncedHabits.moveToCloud() ?: return
        if (hadHabits) markLegacyHabitsImported()
        reminderScheduler.rescheduleAll(habitRepository.allHabits())
    }
    private fun cloudKey() = "habits_in_cloud_${uidOrEmpty()}"

    /** Remembers that the one-time copy of old Firestore habits into Room has run (per user). */
    fun legacyHabitsImported(): Boolean = prefs().getBoolean(importKey(), false)
    fun markLegacyHabitsImported() { prefs().edit().putBoolean(importKey(), true).apply() }
    private fun importKey() = "habits_imported_${uidOrEmpty()}"
    private fun prefs() = app.getSharedPreferences("migrations", Context.MODE_PRIVATE)
}
